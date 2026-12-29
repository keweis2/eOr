package com.gamelaunch.frontend.data.sync

import com.gamelaunch.frontend.util.LegacyTls
import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.gamelaunch.frontend.domain.friends.FriendFolders
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the embedded Syncthing daemon: builds the process that runs the bundled `libsyncthing.so`,
 * and talks to it over its local REST API. The daemon never shows its own web UI — eOr drives it.
 *
 * On first launch the daemon generates `config.xml` (with its own random API key) and binds its GUI
 * to [guiAddress]. We read that generated API key from config.xml rather than trying to inject
 * one — Syncthing 1.x ignores STGUIAPIKEY when a config already exists.
 */
@Singleton
class SyncthingController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val guiAddress = "127.0.0.1:$GUI_PORT"

    private val home: File get() = File(context.filesDir, "syncthing").apply { mkdirs() }
    private val configFile: File get() = File(home, "config.xml")
    private val binary: File get() = File(context.applicationInfo.nativeLibraryDir, "libsyncthing.so")

    private val client = LegacyTls.builder()
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    /** True if the bundled daemon exists for this device's ABI. */
    fun isSupported(): Boolean = binary.exists()

    /** Build (but don't start) the daemon process — the foreground service owns its lifecycle. */
    fun buildProcess(): Process {
        val pb = ProcessBuilder(
            binary.absolutePath,
            "-home", home.absolutePath,
            "-no-browser",
            "-no-restart",
            "-logflags", "0"
        )
        pb.environment().apply {
            put("HOME", home.absolutePath)
            put("STNORESTART", "1")   // we manage the process; don't let it fork-restart
            // One process instead of a monitor with a child: stopping a monitor could leave the child
            // running on its own, still syncing.
            put("STMONITORED", "yes")
            put("STNOUPGRADE", "1")   // never self-upgrade a bundled binary
            put("STGUIADDRESS", guiAddress)
            put("TMPDIR", context.cacheDir.absolutePath)
        }
        pb.redirectErrorStream(true)
        return pb.start()
    }

    /** Poll the REST API until it answers, then return this device's Syncthing ID (`myID`). */
    suspend fun awaitDeviceId(timeoutMs: Long = 25_000): String? = withContext(Dispatchers.IO) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val key = readApiKey()
            if (key != null) {
                val id = getJson("/rest/system/status", key)?.optString("myID")?.takeIf { it.isNotBlank() }
                if (id != null) return@withContext id
            }
            delay(500)
        }
        null
    }

    /** The daemon's API key, parsed from the config.xml it generates on first launch. */
    private fun readApiKey(): String? {
        if (!configFile.exists()) return null
        return runCatching {
            APIKEY_RE.find(configFile.readText())?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun getJson(path: String, apiKey: String): JSONObject? = runCatching {
        val request = Request.Builder()
            .url("http://$guiAddress$path")
            .header("X-API-Key", apiKey)
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string()?.let { JSONObject(it) }
        }
    }.onFailure { Log.d(TAG, "REST $path not ready: ${it.message}") }.getOrNull()

    /** A local folder to sync (one Syncthing "folder"), with a stable ID shared across devices. */
    data class SyncFolder(val id: String, val label: String, val path: String)

    /**
     * Before the daemon starts: use eOr's own ports, and set the save folders' paused state so there's
     * no window where they sync. The very first start has no config yet and gets the ports next time.
     */
    fun prepareConfig(pauseSaveFolders: Boolean) {
        if (!configFile.exists()) return
        val old = configFile.readText()
        val new = withOwnListenPort(withSaveFoldersPaused(old, pauseSaveFolders))
        if (new == old) return
        val tmp = File(home, "config.xml.eor")
        tmp.writeText(new)
        check(tmp.renameTo(configFile)) { "Couldn't update the Syncthing config" }
    }

    /** Pause or resume the save folders on the running daemon. Pausing keeps the files and the links. */
    suspend fun setSaveFoldersPaused(paused: Boolean): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        val folders = getBody("/rest/config/folders", key)?.let { org.json.JSONArray(it) }
            ?: return@withContext false
        (0 until folders.length()).map { folders.getJSONObject(it) }
            .filter { it.optString("id").startsWith(EOR_FOLDER_PREFIX) && it.optBoolean("paused") != paused }
            .all { putJson("/rest/config/folders/${it.getString("id")}", key, it.put("paused", paused)) }
    }

    /** IDs of the player's own linked devices, which share the save folders (friends don't). */
    private fun saveDeviceIds(key: String): List<String>? = runCatching {
        val devices = org.json.JSONArray(getBody("/rest/config/devices", key)!!)
        (0 until devices.length()).map { devices.getJSONObject(it) }
            .filter { it.optString("name") == SAVE_DEVICE_NAME }
            .map { it.getString("deviceID") }
    }.getOrNull()

    /**
     * Register the given save folders with the daemon (idempotent upsert). Each is a sendreceive
     * folder shared with every linked device: the PUT replaces the whole folder, so leaving the
     * devices out would unshare it.
     */
    suspend fun configureFolders(folders: List<SyncFolder>): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        val peers = saveDeviceIds(key) ?: return@withContext false
        folders.all { folder ->
            val body = JSONObject().apply {
                put("devices", org.json.JSONArray(peers.map { JSONObject().put("deviceID", it) }))
                put("id", folder.id)
                put("label", folder.label)
                put("path", folder.path)
                put("type", "sendreceive")
                // Shared storage can refuse chmod (Android 7 does), and then incoming saves never arrive.
                put("ignorePerms", true)
                put("fsWatcherEnabled", true)
                put("rescanIntervalS", 3600)
            }
            putJson("/rest/config/folders/${folder.id}", key, body)
        }
    }

    /** Add a peer device (from a scanned/pasted ID) and share all eOr folders with it. */
    suspend fun addPeer(deviceId: String): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        val id = deviceId.trim().uppercase()
        if (id.isBlank()) return@withContext false
        val device = JSONObject().apply {
            put("deviceID", id)
            put("name", SAVE_DEVICE_NAME)
            // introducer:false — each of your devices is linked explicitly (QR/ID), so we never want a
            // linked device to silently add *its* other peers to your sync. That transitive trust was
            // the main escalation risk if someone were tricked into linking a device that isn't theirs.
            put("introducer", false)
            put("autoAcceptFolders", true)
            put("addresses", org.json.JSONArray(listOf("dynamic")))
        }
        if (!putJson("/rest/config/devices/$id", key, device)) return@withContext false
        // Share every eOr-managed folder with the new peer.
        shareEorFoldersWith(id, key)
    }

    private fun shareEorFoldersWith(deviceId: String, key: String): Boolean = runCatching {
        val req = Request.Builder().url("http://$guiAddress/rest/config/folders").header("X-API-Key", key).build()
        val arrText = client.newCall(req).execute().use { if (!it.isSuccessful) return false else it.body?.string() } ?: return false
        val arr = org.json.JSONArray(arrText)
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            val fid = f.optString("id")
            if (!fid.startsWith(EOR_FOLDER_PREFIX)) continue
            val devices = f.optJSONArray("devices") ?: org.json.JSONArray()
            if ((0 until devices.length()).any { devices.getJSONObject(it).optString("deviceID") == deviceId }) continue
            devices.put(JSONObject().put("deviceID", deviceId))
            f.put("devices", devices)
            putJson("/rest/config/folders/$fid", key, f)
        }
        true
    }.getOrElse { Log.d(TAG, "shareEorFoldersWith failed: ${it.message}"); false }

    private fun putJson(path: String, apiKey: String, body: JSONObject): Boolean = runCatching {
        val request = Request.Builder()
            .url("http://$guiAddress$path")
            .header("X-API-Key", apiKey)
            .put(body.toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { it.isSuccessful }
    }.getOrElse { Log.d(TAG, "PUT $path failed: ${it.message}"); false }

    private fun deleteReq(path: String, apiKey: String): Boolean = runCatching {
        val request = Request.Builder()
            .url("http://$guiAddress$path")
            .header("X-API-Key", apiKey)
            .delete()
            .build()
        client.newCall(request).execute().use { it.isSuccessful }
    }.getOrElse { Log.d(TAG, "DELETE $path failed: ${it.message}"); false }

    private fun getBody(path: String, apiKey: String): String? = runCatching {
        val request = Request.Builder().url("http://$guiAddress$path").header("X-API-Key", apiKey).build()
        client.newCall(request).execute().use { if (!it.isSuccessful) null else it.body?.string() }
    }.getOrNull()

    // ─────────────────────────── Friends (P2P social) ───────────────────────────
    // Fully isolated from Save Sync: friend folders use FRIEND_PREFIX (which does NOT start with
    // "eor-", so shareEorFoldersWith never touches them), peers are added with introducer:false and
    // autoAcceptFolders:false, and only the specific friend is put on each folder's device list —
    // so a friend never receives your save folders and can't discover your other friends.

    /** Deterministic id (same on both devices) for the folder that carries [ownerDeviceId]'s profile. */
    fun profileFolderId(ownerDeviceId: String): String = FriendFolders.profileFolderId(ownerDeviceId)

    /** Upsert my send-only profile folder (holds profile.json), owned by [myDeviceId]. */
    suspend fun configureProfileFolder(myDeviceId: String, path: String): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        upsertProfileFolder(profileFolderId(myDeviceId), "eOr profile", path, "sendonly", key)
    }

    /**
     * Add [friendDeviceId] as a friend peer and wire up the two isolated profile folders (my outbound
     * send-only, their inbound receive-only). Mutual: only becomes an active friendship once they do
     * the same for me. [myDeviceId]/[myProfilePath] locate my outbound folder; [inboundPath] is where
     * their profile.json lands. Used for both an outgoing request and accepting an incoming one.
     */
    suspend fun addFriendPeer(
        friendDeviceId: String,
        myDeviceId: String,
        myProfilePath: String,
        inboundPath: String
    ): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        val fid = friendDeviceId.trim().uppercase()
        if (fid.isBlank()) return@withContext false
        val device = JSONObject().apply {
            put("deviceID", fid)
            put("name", "eOr friend")
            put("introducer", false)        // never let a friend introduce further devices
            put("autoAcceptFolders", false) // never auto-accept folders a friend offers
            put("addresses", org.json.JSONArray(listOf("dynamic")))
        }
        if (!putJson("/rest/config/devices/$fid", key, device)) return@withContext false
        // Share my profile folder with this friend only.
        val myFolderOk = upsertProfileFolder(
            profileFolderId(myDeviceId), "eOr profile", myProfilePath, "sendonly", key, shareWith = fid
        )
        // Receive their profile into an isolated per-friend folder.
        val theirFolderOk = upsertProfileFolder(
            profileFolderId(fid), "eOr friend profile", inboundPath, "receiveonly", key, shareWith = fid
        )
        myFolderOk && theirFolderOk
    }

    private fun upsertProfileFolder(
        id: String, label: String, path: String, type: String, key: String, shareWith: String? = null
    ): Boolean {
        val body = JSONObject().apply {
            put("id", id)
            put("label", label)
            put("path", path)
            put("type", type)
            put("fsWatcherEnabled", true)
            put("rescanIntervalS", 3600)
            if (shareWith != null) {
                // Preserve any devices already on the folder, then add this friend.
                val devices = runCatching {
                    getBody("/rest/config/folders/$id", key)?.let { JSONObject(it).optJSONArray("devices") }
                }.getOrNull() ?: org.json.JSONArray()
                val already = (0 until devices.length()).any { devices.getJSONObject(it).optString("deviceID") == shareWith }
                if (!already) devices.put(JSONObject().put("deviceID", shareWith))
                put("devices", devices)
            }
        }
        return putJson("/rest/config/folders/$id", key, body)
    }

    /** Incoming friend requests: device IDs that tried to connect but aren't configured yet. */
    suspend fun pendingFriendRequests(): List<String> = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext emptyList()
        val body = getBody("/rest/cluster/pending/devices", key) ?: return@withContext emptyList()
        runCatching {
            val obj = JSONObject(body)
            obj.keys().asSequence().toList() // keys are the pending device IDs
        }.getOrDefault(emptyList())
    }

    /** Remove a friend: drop the peer device and both isolated profile folders. */
    suspend fun removeFriendPeer(friendDeviceId: String, myDeviceId: String): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        val fid = friendDeviceId.trim().uppercase()
        deleteReq("/rest/config/folders/${profileFolderId(fid)}", key)
        // Unshare my profile folder from this friend (rewrite its device list without them).
        runCatching {
            getBody("/rest/config/folders/${profileFolderId(myDeviceId)}", key)?.let { txt ->
                val folder = JSONObject(txt)
                val devices = folder.optJSONArray("devices") ?: org.json.JSONArray()
                val kept = org.json.JSONArray()
                for (i in 0 until devices.length()) {
                    val d = devices.getJSONObject(i)
                    if (d.optString("deviceID") != fid) kept.put(d)
                }
                folder.put("devices", kept)
                putJson("/rest/config/folders/${profileFolderId(myDeviceId)}", key, folder)
            }
        }
        deleteReq("/rest/config/devices/$fid", key)
    }

    /** Opt-out teardown: remove every friend device and every friendsync- folder so no data flows. */
    suspend fun teardownFriends(): Boolean = withContext(Dispatchers.IO) {
        val key = readApiKey() ?: return@withContext false
        // Remove all friendsync- folders.
        getBody("/rest/config/folders", key)?.let { arrText ->
            runCatching {
                val arr = org.json.JSONArray(arrText)
                for (i in 0 until arr.length()) {
                    val fid = arr.getJSONObject(i).optString("id")
                    if (fid.startsWith(FRIEND_PREFIX)) deleteReq("/rest/config/folders/$fid", key)
                }
            }
        }
        // Remove all friend devices (named "eOr friend").
        getBody("/rest/config/devices", key)?.let { arrText ->
            runCatching {
                val arr = org.json.JSONArray(arrText)
                for (i in 0 until arr.length()) {
                    val dev = arr.getJSONObject(i)
                    if (dev.optString("name") == "eOr friend") deleteReq("/rest/config/devices/${dev.optString("deviceID")}", key)
                }
            }
        }
        true
    }

    companion object {
        const val EOR_FOLDER_PREFIX = "eor-"
        // Distinct from EOR_FOLDER_PREFIX and intentionally NOT starting with "eor-" so the Save Sync
        // broadcast (shareEorFoldersWith) never shares friend folders and vice-versa.
        val FRIEND_PREFIX = FriendFolders.PREFIX
        private const val TAG = "SyncthingController"
        // Not Syncthing's default 8384: the player's own Syncthing app may be using that one.
        private const val GUI_PORT = 28384
        // Likewise for connections between devices (default 22000). Linked devices find it by discovery.
        private const val LISTEN_PORT = 22384
        private const val SAVE_DEVICE_NAME = "eOr device"
        private val SAVE_FOLDER_RE = Regex("<folder id=\"$EOR_FOLDER_PREFIX.*?</folder>", RegexOption.DOT_MATCHES_ALL)

        /** Syncthing's "default" listeners, with only the port changed. */
        internal fun withOwnListenPort(configXml: String): String = configXml.replace(
            "<listenAddress>default</listenAddress>",
            listOf("tcp://0.0.0.0:$LISTEN_PORT", "quic://0.0.0.0:$LISTEN_PORT", "dynamic+https://relays.syncthing.net/endpoint")
                .joinToString("\n        ") { "<listenAddress>$it</listenAddress>" }
        )

        /** Pause or resume every save folder in a Syncthing config.xml, leaving Friends folders alone. */
        internal fun withSaveFoldersPaused(configXml: String, paused: Boolean): String =
            SAVE_FOLDER_RE.replace(configXml) {
                it.value.replace("<paused>${!paused}</paused>", "<paused>$paused</paused>")
            }
        private val APIKEY_RE = Regex("<apikey>(.*?)</apikey>")
        private val JSON = "application/json".toMediaType()
    }
}

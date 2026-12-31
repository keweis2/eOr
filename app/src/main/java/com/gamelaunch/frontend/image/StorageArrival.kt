package com.gamelaunch.frontend.image

import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * As the home app, eOr starts before Android has made the SD card available. Artwork on the card
 * can't be read until then, and nothing else would tell a picture to try again.
 */
object StorageArrival {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // One check per card, however many pictures wait for it, and none while nothing waits.
    private val arrivals = ConcurrentHashMap<String, SharedFlow<Boolean>>()

    /** True if [path] is on an SD card or shared storage that Android hasn't made available (yet). */
    fun isAwaited(path: String?): Boolean {
        if (path == null || storageRoot(path) == null) return false
        val state = runCatching { Environment.getExternalStorageState(File(path)) }.getOrNull()
        return state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY
    }

    /** Returns once the storage [path] is on can be read. */
    suspend fun await(path: String) {
        val root = storageRoot(path) ?: return
        arrivals.getOrPut(root) {
            flow {
                var checks = 0
                while (true) {
                    emit(!isAwaited(path))
                    // It normally arrives within seconds of startup. After a minute the card is
                    // probably not in the device, so only look now and then.
                    delay(if (++checks < 120) 500L else 5_000L)
                }
            }.shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)
        }.first { it }
    }
}

/** `/storage/1CE5-2B42` or `/storage/emulated/0`; null for eOr's own folder and web addresses. */
internal fun storageRoot(path: String): String? {
    if (!path.startsWith("/storage/")) return null
    val parts = path.split('/').drop(2)
    val name = parts.first().ifEmpty { return null }
    return if (name == "emulated") "/storage/emulated/${parts.getOrNull(1).orEmpty()}" else "/storage/$name"
}

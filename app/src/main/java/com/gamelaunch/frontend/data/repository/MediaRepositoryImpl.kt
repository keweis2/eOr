package com.gamelaunch.frontend.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import com.gamelaunch.frontend.data.db.dao.GameMediaDao
import com.gamelaunch.frontend.data.db.entity.GameMediaEntity
import com.gamelaunch.frontend.data.preferences.AppDataStore
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.MediaUploadType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameMediaDao: GameMediaDao,
    private val dataStore: AppDataStore,
    private val okHttpClient: OkHttpClient
) : MediaRepository {

    private val defaultMediaDir: File
        get() = File(context.filesDir, "media").also { it.mkdirs() }

    /**
     * Folder where scraped media is written. Uses the user's chosen folder (e.g. an SD card) when
     * set and writable — an "eor_media" subfolder inside it — otherwise the app's internal default.
     */
    private suspend fun mediaDir(): File {
        val custom = dataStore.mediaStoragePath.first()
        if (custom.isNotBlank() && !custom.startsWith("content://")) {
            val dir = File(custom, "eor_media")
            val ok = runCatching { dir.mkdirs(); dir.exists() && dir.canWrite() }.getOrDefault(false)
            if (ok) return dir
        }
        return defaultMediaDir
    }

    override suspend fun getMediaForGame(gameId: Long): GameMedia? =
        gameMediaDao.getMediaForGame(gameId)?.toDomain()

    override fun observeMediaForGame(gameId: Long): Flow<GameMedia?> =
        gameMediaDao.observeMediaForGame(gameId).map { it?.toDomain() }

    override fun observeAllMedia(): Flow<Map<Long, GameMedia>> =
        gameMediaDao.observeAllMedia().map { list -> list.associate { it.gameId to it.toDomain() } }

    override suspend fun boxArtSampleForPlatform(platformId: String, limit: Int, locked: Boolean): List<String> =
        gameMediaDao.getBoxArtSampleForPlatform(platformId, limit, locked)

    override fun observeBoxArtLocalPaths(): Flow<List<String>> =
        gameMediaDao.observeBoxArtLocalPaths()

    override suspend fun upsertMedia(media: GameMedia) {
        // @Upsert matches on the primary key `id`, not the unique game_id index. A fresh
        // GameMedia has id = 0, so for a game that already has a media row the insert would
        // conflict and the fallback UPDATE (WHERE id = 0) silently no-ops. Merge against the
        // existing row instead: keep its id, and only overwrite fields the caller actually set.
        val existing = gameMediaDao.getMediaForGame(media.gameId)
        val merged = (existing ?: GameMediaEntity(gameId = media.gameId)).copy(
            bannerLocalPath     = media.bannerLocalPath     ?: existing?.bannerLocalPath,
            boxArtLocalPath     = media.boxArtLocalPath     ?: existing?.boxArtLocalPath,
            boxArtRemoteUrl     = media.boxArtRemoteUrl     ?: existing?.boxArtRemoteUrl,
            screenshotLocalPath = media.screenshotLocalPath ?: existing?.screenshotLocalPath,
            screenshotRemoteUrl = media.screenshotRemoteUrl ?: existing?.screenshotRemoteUrl,
            wheelLogoLocalPath  = media.wheelLogoLocalPath  ?: existing?.wheelLogoLocalPath,
            wheelLogoRemoteUrl  = media.wheelLogoRemoteUrl  ?: existing?.wheelLogoRemoteUrl,
            videoLocalPath      = media.videoLocalPath      ?: existing?.videoLocalPath,
            videoRemoteUrl      = media.videoRemoteUrl      ?: existing?.videoRemoteUrl,
            backgroundLocalPath = media.backgroundLocalPath ?: existing?.backgroundLocalPath,
            miximageLocalPath   = media.miximageLocalPath   ?: existing?.miximageLocalPath,
            miximageRemoteUrl   = media.miximageRemoteUrl   ?: existing?.miximageRemoteUrl,
            scraperTimestampMs  = media.scraperTimestampMs  ?: existing?.scraperTimestampMs,
        )
        gameMediaDao.upsertMedia(merged)
    }

    /**
     * A name no earlier file has. Game ids start over when eOr is installed again, but this folder
     * (often on the SD card) stays, so `boxart/12.jpg` may be a picture of another game. A new name
     * also makes the screen load the new picture instead of the one it remembers for the old name.
     */
    private suspend fun newFile(folder: String, gameId: Long, extension: String): File =
        File(mediaDir(), "$folder/$gameId-${UUID.randomUUID().toString().take(8)}.$extension")

    private suspend fun fetchBoxArt(gameId: Long, url: String, threeD: Boolean): String? =
        downloadFile(url, if (threeD) newFile("3dboxes", gameId, "png") else newFile("boxart", gameId, "jpg"))

    private suspend fun fetchVideo(gameId: Long, url: String) = downloadFile(url, newFile("videos", gameId, "mp4"))
    private suspend fun fetchScreenshot(gameId: Long, url: String) = downloadFile(url, newFile("screenshots", gameId, "jpg"))
    private suspend fun fetchWheelLogo(gameId: Long, url: String) = downloadFile(url, newFile("wheels", gameId, "png"))
    private suspend fun fetchMiximage(gameId: Long, url: String) = downloadFile(url, newFile("miximages", gameId, "png"))

    override suspend fun downloadAndCacheBoxArt(gameId: Long, url: String, threeD: Boolean): String? =
        fetchBoxArt(gameId, url, threeD)?.also { path ->
            val old = gameMediaDao.getMediaForGame(gameId)?.boxArtLocalPath
            gameMediaDao.updateBoxArtLocalPath(gameId, path)
            deleteOwnFile(gameId, old)
        }

    override suspend fun replaceMedia(media: GameMedia, threeD: Boolean) {
        val id = media.gameId
        val old = gameMediaDao.getMediaForGame(id)
        val boxArt = media.boxArtRemoteUrl?.let { fetchBoxArt(id, it, threeD) }
        val screenshot = media.screenshotRemoteUrl?.let { fetchScreenshot(id, it) }
        val wheelLogo = media.wheelLogoRemoteUrl?.let { fetchWheelLogo(id, it) }
        val video = media.videoRemoteUrl?.let { fetchVideo(id, it) }
        val miximage = media.miximageRemoteUrl?.let { fetchMiximage(id, it) }
        // An address is only stored with its file: a dead one would hide the picture the game has now.
        upsertMedia(
            GameMedia(
                gameId              = id,
                boxArtLocalPath     = boxArt,
                boxArtRemoteUrl     = media.boxArtRemoteUrl.takeIf { boxArt != null },
                screenshotLocalPath = screenshot,
                screenshotRemoteUrl = media.screenshotRemoteUrl.takeIf { screenshot != null },
                wheelLogoLocalPath  = wheelLogo,
                wheelLogoRemoteUrl  = media.wheelLogoRemoteUrl.takeIf { wheelLogo != null },
                videoLocalPath      = video,
                videoRemoteUrl      = media.videoRemoteUrl.takeIf { video != null },
                miximageLocalPath   = miximage,
                miximageRemoteUrl   = media.miximageRemoteUrl.takeIf { miximage != null },
                scraperTimestampMs  = media.scraperTimestampMs
            )
        )
        if (boxArt != null) deleteOwnFile(id, old?.boxArtLocalPath)
        if (screenshot != null) deleteOwnFile(id, old?.screenshotLocalPath)
        if (wheelLogo != null) deleteOwnFile(id, old?.wheelLogoLocalPath)
        if (video != null) deleteOwnFile(id, old?.videoLocalPath)
        if (miximage != null) deleteOwnFile(id, old?.miximageLocalPath)
    }

    override suspend fun addedByHand(gameId: Long): Set<MediaUploadType> = withContext(Dispatchers.IO) {
        val media = gameMediaDao.getMediaForGame(gameId) ?: return@withContext emptySet()
        buildSet {
            // Files saved before uploads had their own name are plain "<id>.<ext>". For those: downloads
            // always came with an address and one fixed extension, and never set a screenshot or logo file.
            fun check(type: MediaUploadType, path: String?, wasDownloaded: (File) -> Boolean) {
                val file = path?.let(::File)?.takeIf { it.isOwnMedia() } ?: return
                val plainName = file.nameWithoutExtension == gameId.toString()
                if (file.name.startsWith("$gameId$ADDED_BY_HAND.") || (plainName && !wasDownloaded(file))) add(type)
            }
            check(MediaUploadType.BOX_ART, media.boxArtLocalPath) {
                isPackageIcon(it) ||
                    (media.boxArtRemoteUrl != null && (it.extension == "jpg" || it.parentFile?.name == "3dboxes"))
            }
            check(MediaUploadType.SCREENSHOT, media.screenshotLocalPath) { false }
            check(MediaUploadType.WHEEL, media.wheelLogoLocalPath) { false }
            check(MediaUploadType.MIXIMAGE, media.miximageLocalPath) { media.miximageRemoteUrl != null && it.extension == "png" }
            check(MediaUploadType.VIDEO, media.videoLocalPath) { media.videoRemoteUrl != null }
        }
    }

    /** The icon taken out of a 3DS or Switch game file: a small square, unlike any cover. */
    private fun isPackageIcon(file: File): Boolean {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, size)
        return size.outWidth in 1..256 && size.outWidth == size.outHeight
    }

    /** True for files eOr saved itself, false for an ES-DE library or anything else. */
    private fun File.isOwnMedia(): Boolean {
        val folder = parentFile?.parentFile ?: return false
        return folder.name == "eor_media" || folder == defaultMediaDir
    }

    /** Deletes a file that was just replaced, if eOr made it for this game. */
    private suspend fun deleteOwnFile(gameId: Long, path: String?) = withContext(Dispatchers.IO) {
        val file = path?.let(::File) ?: return@withContext
        if (file.isOwnMedia() && file.name.belongsTo(gameId)) file.delete()
    }

    private fun String.belongsTo(gameId: Long) = startsWith("$gameId.") || startsWith("$gameId-")

    override suspend fun saveEmbeddedBoxArt(gameId: Long, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        runCatching {
            require(bytes.isNotEmpty())
            val extension = bytes.embeddedImageExtension()
                ?: error("Embedded artwork is not a PNG or JPEG")
            val destination = File(mediaDir(), "boxart/${gameId}.$extension")
            destination.parentFile?.mkdirs()
            destination.outputStream().use { it.write(bytes) }
            // A newly scanned game has no game_media row yet, so UPDATE alone silently affects
            // zero rows. Merge through the repository helper to create or update that row.
            upsertMedia(GameMedia(gameId = gameId, boxArtLocalPath = destination.absolutePath))
            destination.absolutePath
        }.getOrNull()
    }

    override suspend fun saveEmbeddedBanner(gameId: Long, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        runCatching {
            val extension = bytes.embeddedImageExtension() ?: error("Banner is not a PNG or JPEG")
            val directory = File(mediaDir(), "banners").also { it.mkdirs() }
            // Fresh key on regeneration: Coil must retry even if the previous cached file vanished.
            val destination = File(directory, "$gameId-embedded-${UUID.randomUUID()}.$extension")
            val part = File(directory, "${destination.name}.part")
            try {
                part.writeBytes(bytes)
                check(part.renameTo(destination))
                upsertMedia(GameMedia(gameId = gameId, bannerLocalPath = destination.absolutePath))
            } catch (error: Exception) {
                destination.delete()
                throw error
            } finally {
                part.delete()
            }
            directory.listFiles()?.filter {
                it.name.startsWith("$gameId-embedded-") && it != destination
            }?.forEach { it.delete() }
            destination.absolutePath
        }.getOrNull()
    }

    override suspend fun saveUploadedMedia(gameId: Long, type: MediaUploadType, bytes: ByteArray): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                require(bytes.isNotEmpty()) { "Empty upload" }
                val imageExt = bytes.embeddedImageExtension()
                val (subdir, ext) = when (type) {
                    MediaUploadType.BOX_ART -> "boxart" to (imageExt ?: "jpg")
                    MediaUploadType.SCREENSHOT -> "screenshots" to (imageExt ?: "jpg")
                    MediaUploadType.WHEEL -> "wheels" to (imageExt ?: "png")
                    MediaUploadType.MIXIMAGE -> "miximages" to (imageExt ?: "png")
                    MediaUploadType.VIDEO -> "videos" to "mp4"
                }
                if (type != MediaUploadType.VIDEO) require(imageExt != null) { "Not a PNG or JPEG image" }

                val dest = File(mediaDir(), "$subdir/$gameId$ADDED_BY_HAND.$ext")
                dest.parentFile?.mkdirs()
                // Write to a .part sibling then atomically rename so a half-received file is never read.
                val part = File(dest.parentFile, "${dest.name}.part")
                part.outputStream().use { it.write(bytes) }
                if (dest.exists()) dest.delete()
                if (!part.renameTo(dest)) error("Could not finalize upload")

                val media = when (type) {
                    MediaUploadType.BOX_ART -> GameMedia(gameId = gameId, boxArtLocalPath = dest.absolutePath)
                    MediaUploadType.SCREENSHOT -> GameMedia(gameId = gameId, screenshotLocalPath = dest.absolutePath)
                    MediaUploadType.WHEEL -> GameMedia(gameId = gameId, wheelLogoLocalPath = dest.absolutePath)
                    MediaUploadType.MIXIMAGE -> GameMedia(gameId = gameId, miximageLocalPath = dest.absolutePath)
                    MediaUploadType.VIDEO -> GameMedia(gameId = gameId, videoLocalPath = dest.absolutePath)
                }
                val old = gameMediaDao.getMediaForGame(gameId)
                upsertMedia(media)
                val replaced = when (type) {
                    MediaUploadType.BOX_ART -> old?.boxArtLocalPath
                    MediaUploadType.SCREENSHOT -> old?.screenshotLocalPath
                    MediaUploadType.WHEEL -> old?.wheelLogoLocalPath
                    MediaUploadType.MIXIMAGE -> old?.miximageLocalPath
                    MediaUploadType.VIDEO -> old?.videoLocalPath
                }
                if (replaced != dest.absolutePath) deleteOwnFile(gameId, replaced)
                dest.absolutePath
            }.getOrNull()
        }

    override suspend fun downloadAndCacheVideo(gameId: Long, url: String): String? =
        fetchVideo(gameId, url)?.also { path ->
            gameMediaDao.updateVideoLocalPath(gameId, path)
        }

    override suspend fun downloadAndCacheScreenshot(gameId: Long, url: String): String? =
        fetchScreenshot(gameId, url)?.also { path ->
            gameMediaDao.updateScreenshotLocalPath(gameId, path)
        }

    override suspend fun downloadAndCacheWheelLogo(gameId: Long, url: String): String? =
        fetchWheelLogo(gameId, url)?.also { path ->
            gameMediaDao.updateWheelLogoLocalPath(gameId, path)
        }

    override suspend fun downloadAndCacheMiximage(gameId: Long, url: String): String? =
        fetchMiximage(gameId, url)?.also { path ->
            gameMediaDao.updateMiximageLocalPath(gameId, path)
        }

    override suspend fun deleteMediaForGame(gameId: Long) {
        gameMediaDao.deleteMediaForGame(gameId)
        // Media may live in either the current folder or the internal default (if the user moved it).
        listOf(mediaDir(), defaultMediaDir).distinct().forEach { base ->
            listOf("boxart", "3dboxes", "videos", "screenshots", "wheels", "miximages", "banners").forEach { dir ->
                File(base, dir).listFiles()
                    ?.filter { it.name.belongsTo(gameId) }
                    ?.forEach { it.delete() }
            }
        }
    }

    /** Saves [url] as [dest]. Null, with nothing left behind, unless a picture or video arrived whole. */
    private suspend fun downloadFile(url: String, dest: File): String? = withContext(Dispatchers.IO) {
        val part = File(dest.parentFile, "${dest.name}.part")
        try {
            dest.parentFile?.mkdirs()
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.byteStream()?.use { input ->
                    part.outputStream().use { output -> input.copyTo(output) }
                }
            }
            dest.absolutePath.takeIf { !part.isMessage() && part.renameTo(dest) }
        } catch (_: Exception) {
            null
        } finally {
            part.delete()
        }
    }

    /** Some servers answer "no such media" with a normal reply: a few words, a web page or nothing. */
    private fun File.isMessage(): Boolean {
        val start = inputStream().use { input -> ByteArray(512).let { it.copyOf(input.read(it).coerceAtLeast(0)) } }
        val text = start.decodeToString().trimStart()
        return (length() < 1024 && start.all { it in 0x20..0x7e || it in 0x09..0x0d }) ||
            text.startsWith("<!doctype html", ignoreCase = true) || text.startsWith("<html", ignoreCase = true)
    }

    private companion object {
        /** Ends the name of a file the user added, so a later scrape can tell it from its own. */
        const val ADDED_BY_HAND = "-added"
    }
}

private fun ByteArray.embeddedImageExtension(): String? = when {
    size >= 8 &&
        this[0] == 0x89.toByte() && this[1] == 0x50.toByte() &&
        this[2] == 0x4e.toByte() && this[3] == 0x47.toByte() &&
        this[4] == 0x0d.toByte() && this[5] == 0x0a.toByte() &&
        this[6] == 0x1a.toByte() && this[7] == 0x0a.toByte() -> "png"
    size >= 3 &&
        this[0] == 0xff.toByte() && this[1] == 0xd8.toByte() &&
        this[2] == 0xff.toByte() -> "jpg"
    else -> null
}

private fun GameMediaEntity.toDomain() = GameMedia(
    id = id,
    gameId = gameId,
    boxArtLocalPath = boxArtLocalPath,
    boxArtRemoteUrl = boxArtRemoteUrl,
    screenshotLocalPath = screenshotLocalPath,
    screenshotRemoteUrl = screenshotRemoteUrl,
    wheelLogoLocalPath = wheelLogoLocalPath,
    wheelLogoRemoteUrl = wheelLogoRemoteUrl,
    videoLocalPath = videoLocalPath,
    videoRemoteUrl = videoRemoteUrl,
    backgroundLocalPath = backgroundLocalPath,
    bannerLocalPath = bannerLocalPath,
    miximageLocalPath = miximageLocalPath,
    miximageRemoteUrl = miximageRemoteUrl,
    scraperTimestampMs = scraperTimestampMs
)

private fun GameMedia.toEntity() = GameMediaEntity(
    id = id,
    gameId = gameId,
    boxArtLocalPath = boxArtLocalPath,
    boxArtRemoteUrl = boxArtRemoteUrl,
    screenshotLocalPath = screenshotLocalPath,
    screenshotRemoteUrl = screenshotRemoteUrl,
    wheelLogoLocalPath = wheelLogoLocalPath,
    wheelLogoRemoteUrl = wheelLogoRemoteUrl,
    videoLocalPath = videoLocalPath,
    videoRemoteUrl = videoRemoteUrl,
    backgroundLocalPath = backgroundLocalPath,
    bannerLocalPath = bannerLocalPath,
    miximageLocalPath = miximageLocalPath,
    miximageRemoteUrl = miximageRemoteUrl,
    scraperTimestampMs = scraperTimestampMs
)

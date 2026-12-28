package com.gamelaunch.frontend.ui.launch

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.ui.screen.detail.boxArtColors
import com.gamelaunch.frontend.ui.screen.detail.boxArtHues
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** How long the cover may take to load, and then to grow. Together, all the time a launch can lose. */
internal const val COVER_LOAD_MS = 90L
internal const val COVER_GROW_MS = 200

/** A cover to grow, over [color] taken from it, or the theme's own color when it has none. */
class LaunchCover(val image: ImageBitmap?, val color: Color?)

/**
 * The cover that grows over the page as a game starts. [LaunchAnimationOverlay] draws it and decides
 * when it is allowed; a launch waits for it only briefly and goes ahead whatever happens to it.
 */
@Singleton
class LaunchAnimation @Inject constructor(private val covers: LaunchCovers) {

    /** Set by the overlay: false in performance mode, on two screens, and while nothing can draw it. */
    var enabled = false

    // Compose state rather than a flow: a page that is stopped behind a game still redraws without it.
    var cover by mutableStateOf<LaunchCover?>(null)
        private set

    /** Shows [game]'s cover and returns once it has grown. Never throws, except when cancelled. */
    suspend fun play(game: Game) {
        if (!enabled) return
        val loaded = try {
            withTimeoutOrNull(COVER_LOAD_MS) { covers.load(game) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        cover = loaded
        delay(COVER_GROW_MS.toLong())
    }

    fun clear() {
        cover = null
    }
}

/** Loads the cover for the launch animation. */
open class LaunchCovers @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
) {
    open suspend fun load(game: Game): LaunchCover? {
        val bitmap = art(mediaRepository.getMediaForGame(game.id)?.effectiveBoxArt)
            ?: appIcon(game)
            ?: return null
        return withContext(Dispatchers.Default) {
            val small = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
            val pixels = IntArray(32 * 32)
            small.getPixels(pixels, 0, 32, 0, 0, 32, 32)
            LaunchCover(bitmap.asImageBitmap(), boxArtHues(pixels)?.let { boxArtColors(it, dark = false).play })
        }
    }

    private suspend fun art(path: String?): Bitmap? {
        if (path == null) return null
        val request = ImageRequest.Builder(context)
            .data(path)
            .size(640)
            .allowHardware(false) // Pixels of a hardware bitmap can't be read.
            .memoryCacheKey("$path#launch")
            .build()
        return ((context.imageLoader.execute(request) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }

    /** Android games often have no cover, so their icon stands in, as it does in the grid. */
    private suspend fun appIcon(game: Game): Bitmap? {
        if (!game.romPath.startsWith("package:")) return null
        return withContext(Dispatchers.IO) {
            context.packageManager.getApplicationIcon(game.romPath.removePrefix("package:")).toBitmap(384, 384)
        }
    }
}

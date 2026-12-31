package com.gamelaunch.frontend.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import coil.size.Scale
import com.gamelaunch.frontend.image.StorageArrival
import com.gamelaunch.frontend.image.boxArtThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Canonical decode size for box-art tiles. Box art is always a local file and
 * Coil never disk-caches local files, so the in-memory cache is the ONLY thing keeping a cover from
 * re-decoding off disk on every scroll. Decoding covers at this bounded size (instead of the source's
 * full resolution) makes each cached bitmap ~100–130 KB in RGB_565 rather than ~1 MB, so a whole
 * system's covers stay resident together and never reload when you scroll away and back. A tile is
 * only a few hundred px wide, so 256 is already sharper than it renders. The game-detail hero uses a
 * separate full-res path (see [fullRes]) so this compact size never blurs the big art.
 */
const val BOX_ART_TILE_PX = 256

@Composable
fun AsyncGameArtwork(
    localPath: String?,
    remoteUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    packageName: String? = null,
    // The game-detail hero shows box art large, so it opts out of the compact tile size and decodes
    // full-res under a distinct memory-cache key — keeping the grid's tiny shared thumbnail from
    // being upscaled into the detail view (and vice-versa).
    fullRes: Boolean = false,
    // Called when it turns out whether there is art to show. It can still arrive with the SD card.
    onMissing: (Boolean) -> Unit = {}
) {
    // Prefer a local file, falling back to the remote URL. We deliberately do NOT probe the
    // filesystem here (File.exists()/length()): that was main-thread I/O running on every tile
    // (re)composition while scrolling, and boxArtLocalPath is only written to Room after a
    // successful download, so a present-but-missing local file is a rare edge (e.g. the user
    // cleared their media dir) that the error state below handles gracefully.
    val data = remember(localPath, remoteUrl) { localPath ?: remoteUrl }

    // A stable, size-independent memory-cache key so a cover decoded once (e.g. prewarmed behind
    // the splash, or seen at a different tile size) is reused everywhere. Without this, Coil's
    // default key includes the request size, so the same art re-decodes per size and flashes the
    // grey placeholder before crossfading in.
    val context = LocalContext.current
    // Counts the times this art was asked for again. Coil only loads again if the request differs.
    var retries by remember(data) { mutableIntStateOf(0) }
    val request = remember(data, fullRes, retries) {
        val builder = ImageRequest.Builder(context)
            .data(data)
            .crossfade(true)
            .setParameter("eor#retries", retries, memoryCacheKey = null)
        if (fullRes) {
            // Detail hero: full resolution, under its own key so it never shares (or evicts) the
            // grid's compact thumbnail.
            builder.memoryCacheKey(data?.let { "$it#full" })
            // Show the grid's small cover at once if it's in memory, then sharpen.
            data?.let { builder.placeholderMemoryCacheKey(it) }
        } else {
            // Tiles: decode once at the compact tile size and cache under the plain path key so every
            // warmer (prewarm, neighbour prefetch) and every surface shares the one resident bitmap.
            builder
                .size(BOX_ART_TILE_PX, BOX_ART_TILE_PX)
                .scale(Scale.FILL)
                .memoryCacheKey(data)
                .boxArtThumbnail()
        }
        builder.build()
    }

    // Plain AsyncImage (not SubcomposeAsyncImage): subcomposition per tile is a well-known
    // LazyGrid scroll-jank source on weak hardware. We render the loading/error visuals from a
    // lightweight onState-driven overlay instead of subcomposed slots — a single recomposition per
    // tile on load, versus subcomposing every tile every frame.
    var state by remember { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }

    Box(modifier) {
        AsyncImage(
            model              = request,
            contentDescription = contentDescription,
            // ES-DE 3D box renders have their own shape and transparent edges — cropping them to the
            // tile cuts the box off, so show them whole.
            contentScale       = if (contentScale == ContentScale.Crop && is3dBox(localPath)) ContentScale.Fit else contentScale,
            modifier           = Modifier.fillMaxSize(),
            onState            = {
                if (it is AsyncImagePainter.State.Error) onMissing(true)
                if (it is AsyncImagePainter.State.Success) onMissing(false)
                state = it
            }
        )

        // Right after startup the SD card may not be there yet: load the art once it is.
        if (state is AsyncImagePainter.State.Error && data != null) {
            LaunchedEffect(data, retries) {
                val arrived = withContext(Dispatchers.IO) {
                    when {
                        StorageArrival.isAwaited(data) -> { StorageArrival.await(data); true }
                        // The card arrived between the failed load and this check.
                        else -> retries == 0 && File(data).isFile
                    }
                }
                if (arrived) retries++
            }
        }

        val current = state
        when {
            // Drawn by AsyncImage: the art, or its small copy while the large one loads.
            current is AsyncImagePainter.State.Success || current.painter != null -> Unit
            current is AsyncImagePainter.State.Error -> ArtworkFallback(packageName)
            else -> Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

/** Shown when box art fails to load: the app's launcher icon for Android apps, else a generic pad. */
@Composable
private fun ArtworkFallback(packageName: String?) {
    val context = LocalContext.current
    val appIconBitmap = remember(packageName) {
        if (packageName != null) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(width = 144, height = 144)
                    .asImageBitmap()
            }.getOrNull()
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (appIconBitmap != null) {
            Image(
                bitmap = appIconBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(0.5f)
            )
        } else {
            Icon(
                Icons.Default.SportsEsports,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** True for ES-DE's 3D box art (`…/downloaded_media/<system>/3dboxes/<game>.png`). */
internal fun is3dBox(path: String?): Boolean =
    path != null && path.replace('\\', '/').contains("/3dboxes/", ignoreCase = true)

package com.gamelaunch.frontend.ui.dualscreen

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.PlaytimeRepository
import com.gamelaunch.frontend.ui.component.AsyncGameArtwork
import com.gamelaunch.frontend.ui.component.boxArtAspectRatio
import com.gamelaunch.frontend.ui.component.formatPlaytime
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Artwork and earlier play time for the game in [NowPlayingPanel]. */
data class NowPlayingDetails(val media: GameMedia?, val previousPlaytimeMs: Long)

/**
 * Repositories for the panel. An entry point rather than a ViewModel: the artwork panel can be
 * hosted by a Presentation, which has no ViewModel store of its own.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface NowPlayingEntryPoint {
    fun mediaRepository(): MediaRepository
    fun playtimeRepository(): PlaytimeRepository
}

/** Finished sessions only, so the live session is added on top without being counted twice. */
private fun nowPlayingDetails(entryPoint: NowPlayingEntryPoint, gameId: Long): Flow<NowPlayingDetails> =
    combine(
        entryPoint.mediaRepository().observeMediaForGame(gameId),
        entryPoint.playtimeRepository().totalPlaytime(gameId),
    ) { media, total -> NowPlayingDetails(media, total) }

/** "0:42", "12:05", "1:02:09": a running clock for the current session. */
internal fun formatSessionClock(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs.coerceAtLeast(0L)) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

/**
 * Nudges the panel a few dp each minute so hours of the same static layout don't mark an OLED
 * panel. Cycles through a small square so it never drifts far from centre.
 */
internal fun burnInShiftDp(elapsedMs: Long): Pair<Int, Int> {
    val steps = listOf(0 to 0, 6 to 0, 6 to 6, 0 to 6, -6 to 6, -6 to 0, -6 to -6, 0 to -6, 6 to -6)
    return steps[((elapsedMs.coerceAtLeast(0L) / 60_000L) % steps.size).toInt()]
}

/**
 * Fills the menu screen while a game runs on the other panel: the game's art, title and system,
 * a live session timer and total play time. Touches are swallowed so a stray tap can't browse
 * the menu underneath mid-game.
 */
@Composable
internal fun NowPlayingPanel(game: NowPlayingGame, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val details by remember(game.gameId) {
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, NowPlayingEntryPoint::class.java)
        nowPlayingDetails(entryPoint, game.gameId)
    }.collectAsState(initial = null)
    val now by produceState(System.currentTimeMillis(), game.startedAtMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000L - value % 1_000L)
        }
    }
    val elapsed = (now - game.startedAtMs).coerceAtLeast(0L)
    val reduceMotion = LocalReduceMotion.current
    val media = details?.media

    val appear by animateFloatAsState(
        targetValue = if (details != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 400),
        label = "nowPlayingAppear",
    )

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        // Backdrop: a blurred, darkened wash of the game's art.
        val backdrop = media?.effectiveScreenshot ?: media?.effectiveMiximage ?: media?.effectiveBoxArt
        if (backdrop != null) {
            val blurred = !reduceMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            AsyncGameArtwork(
                localPath = backdrop,
                remoteUrl = null,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(appear * if (blurred) 0.55f else 0.3f)
                    .then(if (blurred) Modifier.blur(28.dp) else Modifier),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.8f))),
            ),
        )

        val (shiftX, shiftY) = burnInShiftDp(elapsed)
        NowPlayingContent(
            game, media, elapsed, details?.previousPlaytimeMs ?: 0L,
            Modifier.offset(shiftX.dp, shiftY.dp).alpha(appear),
        )
    }
}

/** The game's picture beside its details. The picture never takes more than its share of the width. */
@Composable
internal fun NowPlayingContent(
    game: NowPlayingGame,
    media: GameMedia?,
    elapsedMs: Long,
    previousPlaytimeMs: Long,
    modifier: Modifier = Modifier,
) {
    val packageName = game.romPath.takeIf { it.startsWith("package:") }?.removePrefix("package:")
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 32.dp)) {
        val artMaxHeight = maxHeight * 0.78f
        val artMaxWidth = maxWidth * 0.42f
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(36.dp),
        ) {
            AsyncGameArtwork(
                localPath = media?.boxArtLocalPath,
                remoteUrl = media?.boxArtRemoteUrl,
                contentDescription = game.title,
                packageName = packageName,
                contentScale = ContentScale.Fit,
                fullRes = true,
                // Only upper limits here: with a fixed height, aspectRatio can't shrink a wide
                // cover to fit and draws it over the text instead.
                modifier = Modifier
                    .sizeIn(maxWidth = artMaxWidth, maxHeight = artMaxHeight)
                    .aspectRatio(boxArtAspectRatio(game.platformId), matchHeightConstraintsFirst = true)
                    .testTag(NOW_PLAYING_ART_TAG)
                    .shadow(18.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp)),
            )
            NowPlayingInfo(
                game, media, elapsedMs, previousPlaytimeMs,
                Modifier.weight(1f).testTag(NOW_PLAYING_INFO_TAG),
            )
        }
    }
}

internal const val NOW_PLAYING_ART_TAG = "nowPlayingArt"
internal const val NOW_PLAYING_INFO_TAG = "nowPlayingInfo"

@Composable
private fun NowPlayingInfo(
    game: NowPlayingGame,
    media: GameMedia?,
    elapsedMs: Long,
    previousPlaytimeMs: Long,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(
            "NOW PLAYING",
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
        )
        Spacer(Modifier.height(14.dp))
        val logo = media?.wheelLogoLocalPath ?: media?.wheelLogoRemoteUrl
        if (logo != null) {
            AsyncGameArtwork(
                localPath = logo,
                remoteUrl = null,
                contentDescription = game.title,
                contentScale = ContentScale.Fit,
                fullRes = true,
                modifier = Modifier.fillMaxWidth().height(96.dp),
            )
            Spacer(Modifier.height(8.dp))
        } else {
            Text(
                game.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            platformDisplayName(game.platformId),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(28.dp))
        Text(
            formatSessionClock(elapsedMs),
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
            fontWeight = FontWeight.Light,
        )
        Text(
            "This session",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "${formatPlaytime(previousPlaytimeMs + elapsedMs)} played in total",
            style = MaterialTheme.typography.titleSmall,
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}

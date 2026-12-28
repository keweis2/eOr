package com.gamelaunch.frontend.ui.welcomeback

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.ui.component.AsyncGameArtwork
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.theme.BrandBlue
import kotlinx.coroutines.delay

private const val SHOWN_MS = 5_000L

/**
 * Drops in at the top for a few seconds after a game. It has no button and takes neither focus nor
 * touches, so everything around and behind it keeps working. It sits between the pages' corner buttons.
 */
@Composable
internal fun WelcomeBackCard(card: WelcomeBack?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    // Keep the last one while it slides away.
    var last by remember { mutableStateOf(card) }
    if (card != null) last = card
    LaunchedEffect(card) {
        if (card != null) {
            delay(SHOWN_MS)
            onDone()
        }
    }
    val reduceMotion = LocalReduceMotion.current
    val maxWidth = (LocalConfiguration.current.screenWidthDp - 236).coerceIn(250, 380).dp
    AnimatedVisibility(
        visible = card != null,
        modifier = modifier,
        enter = if (reduceMotion) fadeIn() else fadeIn() +
            slideInVertically(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) { -it },
        exit = if (reduceMotion) fadeOut() else fadeOut() + slideOutVertically { -it },
    ) {
        val shown = last ?: return@AnimatedVisibility
        val shape = RoundedCornerShape(20.dp)
        Row(
            Modifier
                .statusBarsPadding()
                .padding(8.dp)
                .widthIn(max = maxWidth)
                .shadow(10.dp, shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 12.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncGameArtwork(
                localPath = shown.media?.boxArtLocalPath,
                remoteUrl = shown.media?.boxArtRemoteUrl,
                contentDescription = null,
                packageName = if (shown.game.platformId == "android") shown.game.romFilename else null,
                modifier = Modifier.width(44.dp).height(54.dp).clip(RoundedCornerShape(10.dp)),
            )
            Column(Modifier.weight(1f, fill = false)) {
                Text("Welcome back!", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BrandBlue)
                Text(
                    shown.headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                shown.total?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Icon(
                painterResource(R.drawable.ic_donkey_silhouette),
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(30.dp).rotate(8f),
            )
        }
    }
}

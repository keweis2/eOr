package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.BuildConfig
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeState
import com.gamelaunch.frontend.data.scrape.ScrapePhase
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.theme.BrandBlue

/** How far the background artwork scrape is. [total] is 0 until the list of games is ready. */
data class ArtworkProgress(val done: Int, val total: Int, val offline: Boolean = false) {
    val text: String
        get() = when {
            offline -> "Artwork: waiting for internet"
            total == 0 -> "Getting artwork…"
            else -> "Getting artwork… $done of $total"
        }

    /** For a header with little room. */
    val shortText: String
        get() = if (offline) "Offline" else if (total == 0) "" else "${100 * done / total}%"
}

internal fun ArtworkScrapeState.toProgress(): ArtworkProgress? =
    if (phase.isOver) null
    else ArtworkProgress(batch?.completed ?: 0, batch?.total ?: 0, phase == ScrapePhase.OFFLINE)

/**
 * The game scan's little spinner and text, for artwork. A tap opens the progress screen; the
 * controller gets there through Settings › Artwork, so this never takes the focus.
 */
@Composable
internal fun ArtworkProgressIndicator(
    progress: ArtworkProgress,
    onClick: (() -> Unit)?,
    textColor: Color,
    /** Shown next to the spinner; null leaves only the spinner. */
    label: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(CircleShape)
            .focusProperties { canFocus = false }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = progress.text
                if (onClick != null) {
                    role = Role.Button
                    onClick("Show progress") { onClick(); true }
                }
            }
            .height(40.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ring = Modifier.size(14.dp)
        // A scrape can take an hour, too long to keep a spinner turning on a weak device.
        if (progress.offline || LocalReduceMotion.current || BuildConfig.LOW_POWER) {
            CircularProgressIndicator(
                progress = { if (progress.total > 0) progress.done.toFloat() / progress.total else 0f },
                modifier = ring, strokeWidth = 2.dp, color = BrandBlue,
            )
        } else {
            CircularProgressIndicator(modifier = ring, strokeWidth = 2.dp, color = BrandBlue)
        }
        if (!label.isNullOrEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

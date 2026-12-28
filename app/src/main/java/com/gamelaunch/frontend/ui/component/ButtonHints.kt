package com.gamelaunch.frontend.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One controller button and what it does right now. */
internal data class ButtonHint(val button: String, val label: String)

/** True after a controller press, false after a touch. */
val LocalUsingController = compositionLocalOf { false }

/**
 * The slim row at the bottom of a page that says what the controller buttons do. It takes no space
 * while the player is using touch, and never takes focus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ButtonHintRow(hints: List<ButtonHint>, modifier: Modifier = Modifier) {
    if (!LocalUsingController.current || hints.isEmpty()) return
    FlowRow(
        // Hidden from screen readers: it describes a controller, and every action has its own button.
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        hints.forEach { HintPill(it.button, it.label, small = true) }
    }
}

@Composable
internal fun HintPill(button: String, label: String, small: Boolean = false) {
    val badge = if (small) 13.dp else 22.dp
    val text = MaterialTheme.typography.labelMedium.let {
        // Trim the font's own padding too, or it would keep the row tall.
        if (small) it.copy(fontSize = 9.sp, lineHeight = 11.sp, platformStyle = PlatformTextStyle(includeFontPadding = false)) else it
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
                .defaultMinSize(minWidth = badge, minHeight = badge)
                .padding(horizontal = if (small) 4.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(button, style = text, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
        Spacer(Modifier.width(if (small) 3.dp else 6.dp))
        Text(label, style = text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), maxLines = 1)
    }
}

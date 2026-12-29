package com.gamelaunch.frontend.ui.dualscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamelaunch.frontend.ui.theme.softPill
import com.gamelaunch.frontend.ui.theme.tabSoftColors

/** What the artwork screen says about the setting that has the highlight on the menu screen. */
data class SettingsHelp(
    val icon: ImageVector? = null,
    val title: String = "Settings",
    val text: String = "",
    val value: String? = null,
    /** Show a small Home in the chosen theme instead of words. */
    val showTheme: Boolean = false,
)

/** Where a settings page publishes its [SettingsHelp]. Null on a device with one screen. */
val LocalSettingsHelp = staticCompositionLocalOf<((SettingsHelp) -> Unit)?> { null }

@Composable
internal fun SettingsHelpPanel(help: SettingsHelp, modifier: Modifier = Modifier) {
    val soft = tabSoftColors(patternSubdued = true)
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(104.dp).softPill(soft, depth = 4.dp, pressed = { 0f }), contentAlignment = Alignment.Center) {
            Icon(
                help.icon ?: Icons.Filled.Settings, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(52.dp),
            )
        }
        Text(
            help.title, fontSize = 28.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (help.text.isNotBlank()) {
            Text(
                help.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 430.dp),
            )
        }
        if (!help.value.isNullOrBlank()) {
            Text(
                help.value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            )
        }
    }
}

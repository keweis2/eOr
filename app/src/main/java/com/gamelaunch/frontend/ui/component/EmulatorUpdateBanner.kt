package com.gamelaunch.frontend.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.NeonPurple
import kotlinx.coroutines.delay

private const val BANNER_SHOWN_MS = 10_000L

/**
 * A slim top banner shown when installed emulators have newer releases. Tapping it opens Obtainium
 * to update them; the × closes it early. It shows once per new release.
 */
@Composable
fun EmulatorUpdateBanner(
    count: Int,
    onOpen: () -> Unit,
    onShown: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Leaves by itself: it is touch only, so a controller has no way to close it.
    LaunchedEffect(Unit) {
        onShown()
        delay(BANNER_SHOWN_MS)
        onDismiss()
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(NeonPurple, ElectricBlue)))
            // Touch only: never a d-pad/gamepad focus target, or it could take focus from the screen
            // underneath and swallow A (e.g. open Obtainium instead of launching the game).
            .focusProperties { canFocus = false }
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            "$count emulator update${if (count != 1) "s" else ""} available — tap to update.",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Default.Close,
            contentDescription = "Dismiss",
            tint = Color.White,
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(50))
                .focusProperties { canFocus = false }
                .clickable(onClick = onDismiss)
                .padding(2.dp)
        )
    }
}

package com.gamelaunch.frontend.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.theme.BrandBlue
import com.gamelaunch.frontend.ui.theme.FocusRing
import com.gamelaunch.frontend.ui.theme.IceWhite
import com.gamelaunch.frontend.ui.theme.LocalDarkMode
import com.gamelaunch.frontend.ui.theme.TileText
import kotlinx.coroutines.delay

/**
 * A page with nothing on it yet: Otto, one line, and one button that leads somewhere useful.
 * The button is the page's only one, so the page's key handler presses it with A.
 */
@Composable
internal fun EmptyPage(
    message: String,
    buttonLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mood: MascotMood = MascotMood.IDLE,
) {
    // Lists are empty for a moment while they load; don't flash Otto then.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(250); shown = true }
    if (!shown) return

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val short = maxHeight < 220.dp
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = if (short) 4.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (short) 8.dp else 16.dp),
        ) {
            Mascot(mood, Modifier.padding(top = 8.dp), size = if (short) 48.dp else 88.dp, animated = !LocalReduceMotion.current)
            Text(
                message,
                style = MaterialTheme.typography.titleMedium,
                color = if (LocalDarkMode.current) IceWhite else TileText,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            if (buttonLabel != null) {
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue, contentColor = Color.White),
                    border = if (LocalUsingController.current) BorderStroke(2.5.dp, FocusRing) else null,
                ) { Text(buttonLabel, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

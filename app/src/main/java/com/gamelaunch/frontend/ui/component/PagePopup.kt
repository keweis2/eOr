package com.gamelaunch.frontend.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.gamelaunch.frontend.launcher.LaunchProblem
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import com.gamelaunch.frontend.ui.theme.FocusRing

/** A question or message drawn over a page. With no [dismissLabel] it has a single button. */
internal class PagePopup(
    val title: String,
    val text: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit,
    val dismissLabel: String? = null,
    /** Which button starts highlighted. Use false when confirming takes something away. */
    val confirmFirst: Boolean = true,
) {
    /** Handles one controller press and returns whether the confirm button is highlighted after it. */
    fun press(key: Key, confirmFocused: Boolean): Boolean {
        when (key) {
            Key.DirectionLeft -> return dismissLabel == null
            Key.DirectionRight -> return true
            GamepadA, Key.DirectionCenter, Key.Enter -> if (confirmFocused) onConfirm() else onDismiss()
            GamepadB, Key.Back -> onDismiss()
        }
        return confirmFocused
    }
}

/**
 * Draws [popup] over a page, which also drives it from its key handler. Buttons use tap
 * gestures rather than clickable so they never take focus away from the page.
 */
@Composable
internal fun PagePopupCard(popup: PagePopup, confirmFocused: Boolean) {
    val onDismiss by rememberUpdatedState(popup.onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(10f)
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 16.dp),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .semantics { paneTitle = popup.title }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    popup.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    popup.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    popup.dismissLabel?.let { PopupButton(it, focused = !confirmFocused, onClick = popup.onDismiss) }
                    PopupButton(popup.confirmLabel, focused = confirmFocused, onClick = popup.onConfirm)
                }
            }
        }
    }
}

@Composable
private fun PopupButton(label: String, focused: Boolean, onClick: () -> Unit) {
    val latestOnClick by rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(50)
    val scheme = MaterialTheme.colorScheme
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (focused) scheme.onPrimary else scheme.onSurface,
        modifier = Modifier
            .clip(shape)
            .background(if (focused) scheme.primary else scheme.surfaceContainerHighest)
            .then(if (focused) Modifier.border(2.5.dp, FocusRing, shape) else Modifier)
            .semantics {
                role = Role.Button
                selected = focused
                onClick { latestOnClick(); true }
            }
            .pointerInput(Unit) { detectTapGestures { latestOnClick() } }
            .padding(horizontal = 22.dp, vertical = 12.dp),
    )
}

/** The one message for a failed launch, wherever it happened. [onChooseEmulator] is null while locked. */
internal fun launchProblemPopup(
    problem: LaunchProblem,
    onChooseEmulator: ((platformId: String) -> Unit)?,
    onDismiss: () -> Unit,
): PagePopup {
    val platformId = problem.platformId
    if (platformId == null || onChooseEmulator == null) {
        return PagePopup(problem.title, problem.text, confirmLabel = "OK", onConfirm = onDismiss, onDismiss = onDismiss)
    }
    return PagePopup(
        title = problem.title,
        text = problem.text,
        confirmLabel = "Choose emulator",
        onConfirm = { onDismiss(); onChooseEmulator(platformId) },
        dismissLabel = "Not now",
        onDismiss = onDismiss,
    )
}

/** What the controller buttons do while a popup or small menu is open. */
internal val PopupButtonHints = listOf(ButtonHint("A", "Choose"), ButtonHint("B", "Close"))

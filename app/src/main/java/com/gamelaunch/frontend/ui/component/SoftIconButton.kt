package com.gamelaunch.frontend.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.theme.FocusRing
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.theme.SoftColors
import com.gamelaunch.frontend.ui.theme.softColors
import com.gamelaunch.frontend.ui.theme.softPill

/**
 * Every round icon button is this size. Compose lets a touch land up to 48dp wide on smaller
 * buttons, the size Android recommends, and [SoftIconButtonGap] keeps neighbours from overlapping there.
 */
val SoftIconButtonSize = 40.dp
val SoftIconButtonGap = 8.dp

/** Space above a page's top buttons: small, but enough that they and their glow stay clear of the edge. */
val TopEdgeGap = 8.dp

/**
 * Keeps a page's top clear of a camera cutout. The status bar needs no room because eOr hides it, but
 * before Android 11 its inset stays while it's hidden, so padding for it left a gap.
 */
@Composable
fun Modifier.topCutoutPadding(): Modifier = windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))

/**
 * The app's round icon button, soft like the Home tabs: raised from the page in the page's own
 * color, and pushed in while it is held. Pass the [colors] of whatever it lies on.
 */
@Composable
fun SoftIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: SoftColors = rememberSoftColors(MaterialTheme.colorScheme.surface),
    tint: Color = colors.text,
    /** Shows the focus ring for screens that move their own highlight. */
    highlighted: Boolean = false,
    canFocus: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val held by interaction.collectIsPressedAsState()
    val pressed by animateFloatAsState(
        if (held) 1f else 0f,
        if (LocalReduceMotion.current) snap() else tween(120),
        label = "softIconButton",
    )
    // Some themes have a dark ring, which would be lost on a dark page.
    val lostRing = colors.text.luminance() > 0.5f && FocusRing.luminance() < 0.2f
    val ring = if (lostRing) colors.text else FocusRing
    Box(
        modifier
            .size(SoftIconButtonSize)
            .onFocusChanged { focused = it.isFocused }
            .softPill(colors, depth = 3.dp, pressed = { pressed })
            .then(if (focused || highlighted) Modifier.border(2.5.dp, ring, CircleShape) else Modifier)
            // Clickables ignore the gamepad A button, so without this A would fall through to the page.
            .onKeyEvent { event ->
                if (event.key != GamepadA) return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onClick()
                true
            }
            .then(if (canFocus) Modifier else Modifier.focusProperties { this.canFocus = false })
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** The back button of a screen with a title bar. */
@Composable
fun TopBarBackButton(onBack: () -> Unit) {
    SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, Modifier.padding(start = 12.dp, end = 8.dp))
}

@Composable
fun rememberSoftColors(background: Color): SoftColors = remember(background) { softColors(background) }

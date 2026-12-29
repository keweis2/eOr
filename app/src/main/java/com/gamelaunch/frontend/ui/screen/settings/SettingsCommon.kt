package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.FocusRing
import com.gamelaunch.frontend.ui.theme.LightBg
import com.gamelaunch.frontend.ui.theme.LocalDarkMode
import com.gamelaunch.frontend.ui.theme.LocalThemeWallpaper
import com.gamelaunch.frontend.ui.theme.NavyBg
import com.gamelaunch.frontend.ui.theme.SoftColors
import com.gamelaunch.frontend.ui.theme.readableTextOn
import com.gamelaunch.frontend.ui.theme.softPill
import com.gamelaunch.frontend.ui.theme.tabSoftColors
import kotlinx.coroutines.delay

// ── Shared settings primitives (extracted from the former SettingsScreen monolith) ──

/**
 * Holds the click action of whichever settings control currently has d-pad focus. Compose's
 * [clickable] only self-activates on Enter / DPAD-center, not the gamepad **A** button
 * (KEYCODE_BUTTON_A), so the screen-level key handler reads this to fire A on the focused control.
 *
 * Null outside [SettingsDetailScaffold] — e.g. inside a Dialog, which is its own window and is
 * often composed next to the scaffold rather than in it. Controls still work there (touch,
 * Enter / DPAD-center); they just aren't registered for the scaffold's A-button handler.
 */
internal val LocalFocusedAction = compositionLocalOf<MutableState<(() -> Unit)?>?> { null }

/** The theme's focus ring, or a color that shows where that ring would be lost on these light or dark panels. */
@Composable
internal fun visibleFocusRing(): Color {
    val text = MaterialTheme.colorScheme.onSurface
    val ring = FocusRing
    val darkPage = text.luminance() > 0.5f
    return when {
        darkPage && ring.luminance() < 0.2f -> text
        !darkPage && ring.luminance() > 0.5f -> ElectricBlue.takeIf { it.luminance() < 0.5f } ?: text
        else -> ring
    }
}

/**
 * Turns a settings control into a d-pad focus target: draws a highlight ring while focused, registers
 * its [onClick] so the screen's A-button handler can activate it, and keeps the ordinary touch click.
 * Use this in place of [clickable] on interactive settings rows/chips/buttons.
 */
@Composable
internal fun Modifier.dpadFocusable(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(10.dp),
    /** Ring colour; screens on busy/light backgrounds can pass a higher-contrast one. */
    focusColor: Color = visibleFocusRing(),
    focusWidth: Dp = 2.dp,
    role: Role? = null,
    onClick: () -> Unit
): Modifier {
    if (!enabled) return this
    val focusedAction = LocalFocusedAction.current
    var focused by remember { mutableStateOf(false) }
    // A stable per-instance action that always calls the latest onClick. Registering this fixed
    // reference (rather than the fresh lambda each recomposition) lets us safely clear it on unfocus:
    // otherwise focusing a control that doesn't register an action (a text field, a slider) would
    // leave a previous button's action in LocalFocusedAction and A would fire the wrong control.
    val latestOnClick by rememberUpdatedState(onClick)
    val stableAction = remember { { latestOnClick() } }
    // Only a touch tints the control. Material's own effect would also dim it while it has the highlight.
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val pressTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    return this
        .onFocusChanged {
            focused = it.isFocused
            if (focusedAction != null) {
                if (it.isFocused) {
                    focusedAction.value = stableAction
                } else if (focusedAction.value === stableAction) {
                    // Only clear if we're still the registered action (focus may have already moved on).
                    focusedAction.value = null
                }
            }
        }
        .border(
            width = if (focused) focusWidth else 0.dp,
            color = if (focused) focusColor else Color.Transparent,
            shape = shape
        )
        .clip(shape)
        .drawBehind { if (pressed) drawRect(pressTint) }
        .clickable(interactions, indication = null, role = role, onClick = onClick)
}

/**
 * State + modifier for a text field that behaves under d-pad control: moving focus onto it only
 * highlights it (no keyboard), and the on-screen keyboard opens only on explicit activation — the
 * gamepad **A** button or a touch tap. When the keyboard closes, the field drops back to
 * highlight-only so the d-pad can navigate away again (leaving it "editing" would trap the d-pad and
 * kill navigation). Apply [DpadEditableField.readOnly] to the field's `readOnly` and
 * [DpadEditableField.modifier] to its `modifier`.
 */
internal class DpadEditableField(
    val readOnly: Boolean,
    val modifier: Modifier,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberDpadEditableField(onDone: () -> Unit = {}): DpadEditableField {
    val focusedAction = LocalFocusedAction.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val latestOnDone by rememberUpdatedState(onDone)
    val imeVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    var editing by remember { mutableStateOf(false) }

    // Typing ended: the keyboard closed, or the player moved on.
    var typed by remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (editing) typed = true
        else if (typed) { typed = false; latestOnDone() }
    }

    // Wait for the editable field's input connection. The insets-controller
    // show path can fail when Android hosts this window's IME on a different display.
    LaunchedEffect(editing) {
        if (editing) {
            val input = view.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            do {
                delay(16)
            } while (!view.hasWindowFocus() || !view.onCheckIsTextEditor() || input?.isActive(view) != true)
            // isActive above checks connection readiness, never keyboard visibility.
            input.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            var wasVisible = false
            while (true) {
                delay(50)
                if (imeVisible) wasVisible = true
                else if (wasVisible) {
                    editing = false
                    // Older Android versions bring the system bars back with the keyboard and leave them there.
                    (view.context as? android.app.Activity)?.window?.let {
                        WindowInsetsControllerCompat(it, it.decorView).hide(WindowInsetsCompat.Type.systemBars())
                    }
                    break
                }
            }
        }
    }

    // The page moves out of the keyboard's way, and back when typing ends.
    val page = LocalSettingsPageState.current
    if (editing) DisposableEffect(page) {
        page?.typing = true
        onDispose { page?.typing = false }
    }

    val activate = remember { { editing = true } }
    val modifier = Modifier
        .focusRequester(focusRequester)
        .onFocusChanged {
            if (it.isFocused) {
                focusedAction?.value = activate
            } else {
                editing = false
                if (focusedAction?.value === activate) focusedAction.value = null
            }
        }
        // Catch A/Center/Enter in the preview phase — before the focused text field's own key
        // handling can swallow it — to enter edit mode. Registering the action in LocalFocusedAction
        // above is not enough on its own because the field consumes the button first.
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                GamepadA, Key.DirectionCenter, Key.Enter ->
                    if (!editing) { editing = true; true } else false
                // While highlight-only (not editing), drive navigation ourselves so the read-only
                // text field can't swallow the d-pad and strand focus. While editing, let the field
                // have the keys (cursor movement) — the user leaves edit mode by closing the keyboard.
                Key.DirectionUp -> if (!editing) { focusManager.moveFocus(FocusDirection.Up); true } else false
                Key.DirectionDown -> if (!editing) { focusManager.moveFocus(FocusDirection.Down); true } else false
                Key.DirectionLeft -> if (!editing) { focusManager.moveFocus(FocusDirection.Left); true } else false
                Key.DirectionRight -> if (!editing) { focusManager.moveFocus(FocusDirection.Right); true } else false
                else -> false
            }
        }
        // Touch: a tap enters edit mode. Uses pointerInput (not clickable) on purpose — clickable
        // would add its own focus target that steals d-pad focus from the actual text field, so the
        // editable field could never gain focus and the keyboard would never open.
        .pointerInput(Unit) {
            // The inner read-only TextField consumes taps during Main. Observe Initial without
            // consuming events so activation still runs and text selection/scrolling keep working.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var tap = true
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.size != 1 ||
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        tap = false
                    }
                    if (!change.pressed) {
                        if (tap) {
                            focusRequester.requestFocus()
                            editing = true
                        }
                        break
                    }
                }
            }
        }
    return DpadEditableField(readOnly = !editing, modifier = modifier)
}


private val FieldShape = RoundedCornerShape(14.dp)

/**
 * A text field for a settings page: the highlight can pass over it, and A or a tap starts typing.
 * [onDone] runs when typing ends.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    placeholder: String? = null,
    onDone: () -> Unit = {},
) {
    val field = rememberDpadEditableField(onDone)
    val page = LocalSettingsPageState.current
    val setting = remember(label) {
        FocusedSetting(key = "field:$label", title = label, help = "Opens the keyboard.", value = null, action = "Type")
    }
    // With the keyboard open, the button that uses the text should be in sight too. On a screen too
    // low for both, the field wins.
    val inView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val below = with(LocalDensity.current) { 64.dp.toPx() }
    val show: suspend () -> Unit = remember(below) {
        {
            inView.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + below))
            inView.bringIntoView()
        }
    }
    // Typing starts behind the text that is already there, not in front of it.
    var text by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    LaunchedEffect(value, field.readOnly) {
        if (field.readOnly && value != text.text) text = TextFieldValue(value, TextRange(value.length))
    }
    OutlinedTextField(
        value = text,
        onValueChange = {
            val changed = it.text != text.text
            text = it
            if (changed) onValueChange(it.text)
        },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        readOnly = field.readOnly,
        singleLine = true,
        shape = FieldShape,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else KeyboardType.Text,
            autoCorrect = false,
            imeAction = ImeAction.Done,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = visibleFocusRing(),
            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
        ),
        modifier = modifier
            .bringIntoViewRequester(inView)
            .onSizeChanged { size = it }
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .onFocusChanged {
                if (it.isFocused) {
                    page?.adjust = null
                    page?.showCurrent = show
                    page?.current = setting
                } else if (page?.current?.key == setting.key) {
                    page.current = null
                }
            }
            .then(field.modifier),
    )
}

/** The panel behind a group of rows: a touch lighter than the page, and solid enough over a photo. */
@Composable
internal fun Modifier.softPanel(): Modifier {
    val dark = LocalDarkMode.current
    val photo = LocalThemeWallpaper.current != null
    val shape = RoundedCornerShape(18.dp)
    val fill = when {
        photo -> (if (dark) NavyBg else LightBg).copy(alpha = 0.78f)
        dark -> Color.White.copy(alpha = 0.055f)
        else -> Color.White.copy(alpha = 0.6f)
    }
    val edge = Brush.verticalGradient(
        if (dark) listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f))
        else listOf(Color.White.copy(alpha = 0.9f), Color.Black.copy(alpha = 0.07f))
    )
    return this.clip(shape).background(fill).border(1.dp, edge, shape)
}

/** The raised look of a soft button, pushed in while [pressed]. */
internal fun Modifier.softFace(colors: SoftColors, pressed: Boolean = false): Modifier =
    softPill(colors, depth = 2.dp, pressed = { if (pressed) 1f else 0f })

@Composable
internal fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 10.dp, top = 4.dp)
    )
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().softPanel().padding(14.dp), content = content)
}

@Composable
internal fun CardSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) =
    SwitchRow(label, checked, onCheckedChange)

/** The main button of a page, in the theme's accent. */
@Composable
internal fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) = PillButton(text, onClick, modifier, enabled, loading, fill = ElectricBlue, textColor = readableTextOn(ElectricBlue))

/** A soft button in the color of the page. */
@Composable
internal fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) = PillButton(text, onClick, modifier, enabled, loading = false, fill = null, textColor = contentColor)

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    loading: Boolean,
    fill: Color?,
    textColor: Color,
) {
    val colors = tabSoftColors(patternSubdued = true).let { if (fill != null) it.copy(fill = fill) else it }
    Box(
        modifier = modifier
            .alpha(if (enabled || loading) 1f else 0.5f)
            .heightIn(min = 42.dp)
            .softFace(colors)
            .dpadFocusable(enabled = enabled, shape = CircleShape, focusWidth = 2.5.dp, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = textColor, strokeWidth = 2.dp)
        } else {
            Text(
                text, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = textColor,
                textAlign = TextAlign.Center, maxLines = 2,
            )
        }
    }
}

@Composable
internal fun StatusRow(
    icon: ImageVector,
    text: String,
    color: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
internal fun LoadingStatusRow(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            color = ElectricBlue,
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** One of a few side by side choices: raised, or pushed in when it is the chosen one. */
@Composable
internal fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .softFace(tabSoftColors(patternSubdued = true), pressed = selected)
            .dpadFocusable(shape = CircleShape, focusWidth = 2.5.dp, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

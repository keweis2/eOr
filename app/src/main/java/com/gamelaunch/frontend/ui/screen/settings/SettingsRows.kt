package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.tabSoftColors

/** What the row with the highlight says and does. Feeds the button hints and the other screen. */
internal data class FocusedSetting(
    val key: String,
    val title: String,
    val help: String,
    val value: String?,
    /** What A does here, for the button hints. */
    val action: String,
    /** True when Left and Right change the value. */
    val adjustable: Boolean = false,
    val showTheme: Boolean = false,
    /** Shown on the other screen in place of the category's own. */
    val icon: ImageVector? = null,
)

/** The controller's place on one settings page. */
@Stable
internal class SettingsPageState(lastKey: MutableState<String?>) {
    /** The row to come back to, also after opening a deeper page. */
    var lastKey by lastKey
    var current by mutableStateOf<FocusedSetting?>(null)
    var adjust: ((Int) -> Unit)? = null
    /** Scrolls to the row with the highlight. */
    var showCurrent: (suspend () -> Unit)? = null
    /** True while the player types in a field here, so the page keeps clear of the keyboard. */
    var typing by mutableStateOf(false)
    val requesters = mutableMapOf<String, FocusRequester>()
}

internal val LocalSettingsPageState = compositionLocalOf<SettingsPageState?> { null }

/** Makes a row the highlight can land on, and tells the page what it is while it has it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.settingRow(
    setting: FocusedSetting,
    enabled: Boolean,
    role: Role?,
    adjust: ((Int) -> Unit)? = null,
    shape: Shape = RowShape,
    focusWidth: Dp = 2.5.dp,
    onClick: () -> Unit,
): Modifier {
    val page = LocalSettingsPageState.current
    val requester = remember { FocusRequester() }
    val inView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val latestAdjust by rememberUpdatedState(adjust)
    DisposableEffect(page, setting.key) {
        page?.requesters?.set(setting.key, requester)
        onDispose {
            page?.requesters?.remove(setting.key, requester)
            if (page?.current?.key == setting.key) {
                page.current = null
                page.adjust = null
            }
        }
    }
    // The value can change while the row keeps the highlight.
    if (focused) SideEffect { page?.current = setting }
    return this
        .bringIntoViewRequester(inView)
        .focusRequester(requester)
        .onFocusChanged {
            focused = it.isFocused
            if (page == null) return@onFocusChanged
            if (it.isFocused) {
                page.lastKey = setting.key
                page.current = setting
                page.showCurrent = { inView.bringIntoView() }
                page.adjust = if (adjust != null) ({ step -> latestAdjust?.invoke(step) }) else null
            } else if (page.current?.key == setting.key) {
                page.current = null
                page.adjust = null
            }
        }
        .dpadFocusable(enabled = enabled, shape = shape, focusWidth = focusWidth, role = role, onClick = onClick)
}

private val RowShape = RoundedCornerShape(16.dp)

@Composable
private fun RowFrame(
    title: String,
    status: String?,
    modifier: Modifier,
    enabled: Boolean,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!status.isNullOrBlank()) {
                Text(
                    status,
                    fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** On or off. */
@Composable
internal fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    status: String? = null,
    help: String = "",
    enabled: Boolean = true,
) {
    val setting = FocusedSetting(title, title, help, if (checked) "On" else "Off", if (checked) "Turn off" else "Turn on")
    RowFrame(
        title, status,
        Modifier
            .settingRow(setting, enabled, Role.Switch) { onCheckedChange(!checked) }
            .semantics { toggleableState = ToggleableState(checked) },
        enabled,
    ) { SoftSwitch(checked) }
}

/** The switch itself. The row around it takes the touches. */
@Composable
internal fun SoftSwitch(checked: Boolean) {
    val still = LocalReduceMotion.current
    val x by animateDpAsState(if (checked) 21.dp else 3.dp, if (still) snap() else tween(140), label = "switch")
    val track by animateColorAsState(
        if (checked) ElectricBlue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
        if (still) snap() else tween(140), label = "switchTrack",
    )
    // An edge keeps the switch visible when the accent is close to the page color.
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    Box(Modifier.size(42.dp, 24.dp).clip(CircleShape).background(track).border(1.dp, edge, CircleShape)) {
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 3.dp.roundToPx()) }
                .size(18.dp)
                .background(Color.White, CircleShape)
                .border(1.dp, Color.Black.copy(alpha = 0.18f), CircleShape)
        )
    }
}

/** Opens something: a page one step deeper, or one of Android's. */
@Composable
internal fun LinkRow(
    title: String,
    status: String? = null,
    help: String = "",
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val setting = FocusedSetting(title, title, help, status, "Open")
    RowFrame(title, status, Modifier.settingRow(setting, enabled, Role.Button, onClick = onClick), enabled, leading) {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp),
        )
    }
}

/** Does something right away. The [button] word says what. */
@Composable
internal fun ActionRow(
    title: String,
    button: String,
    status: String? = null,
    help: String = "",
    enabled: Boolean = true,
    busy: Boolean = false,
    /** Set it when two rows on a page can have the same title. */
    key: String = title,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val setting = FocusedSetting(key, title, help, status, button)
    // A busy row keeps the highlight, or it would jump away under the player's thumb.
    RowFrame(
        title, status,
        Modifier.settingRow(setting, enabled, Role.Button) { if (!busy) onClick() },
        enabled, leading,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = ElectricBlue, strokeWidth = 2.dp)
        } else {
            SoftButtonFace(button)
        }
    }
}

/** One of a few choices. Left and Right change it, and A or a tap takes the next. */
@Composable
internal fun <T> PickRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    status: String? = null,
    help: String = "",
    showTheme: Boolean = false,
) {
    val index = options.indexOf(selected).coerceAtLeast(0)
    val move = { step: Int -> if (options.size > 1) onSelect(options[(index + step).mod(options.size)]) }
    val value = label(selected)
    val setting = FocusedSetting(title, title, help, value, "Next", adjustable = true, showTheme = showTheme)
    RowFrame(
        title, status,
        Modifier
            .settingRow(setting, true, Role.Button, adjust = move) { move(1) }
            .semantics {
                stateDescription = value
                customActions = listOf(CustomAccessibilityAction("Previous choice") { move(-1); true })
            },
        true,
    ) {
        Row(Modifier.clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
            PickArrow(Icons.AutoMirrored.Filled.KeyboardArrowLeft) { move(-1) }
            Text(
                value,
                fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
                modifier = Modifier.widthIn(min = 56.dp),
            )
            PickArrow(Icons.AutoMirrored.Filled.KeyboardArrowRight) { move(1) }
        }
    }
}

@Composable
private fun PickArrow(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .focusProperties { canFocus = false }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** One of a list where only one can be chosen. */
@Composable
internal fun ChoiceRow(
    title: String,
    chosen: Boolean,
    status: String? = null,
    help: String = "",
    key: String = title,
    onClick: () -> Unit,
) {
    val setting = FocusedSetting(key, title, help, if (chosen) "Chosen" else null, "Choose")
    RowFrame(
        title, status,
        Modifier.settingRow(setting, true, Role.RadioButton, onClick = onClick).semantics { selected = chosen },
        enabled = true,
    ) {
        if (chosen) {
            Icon(
                Icons.Filled.CheckCircle, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Only says something, such as the state of an emulator. */
@Composable
internal fun InfoRow(title: String, status: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    RowFrame(title, status, Modifier, enabled = true, trailing = trailing)
}

/** The theme swatches, all in one row. */
@Composable
internal fun SwatchRow(
    title: String,
    value: String,
    help: String,
    onStep: (Int) -> Unit,
    swatches: @Composable () -> Unit,
) {
    val setting = FocusedSetting(title, title, help, value, "Next", adjustable = true, showTheme = true)
    Column(
        Modifier
            .settingRow(setting, true, Role.Button, adjust = onStep) { onStep(1) }
            .semantics {
                stateDescription = value
                customActions = listOf(CustomAccessibilityAction("Previous theme") { onStep(-1); true })
            }
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
        swatches()
    }
}

/** A sentence or two above the rows of a page. */
@Composable
internal fun SettingsNote(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = color,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

/** Rows that belong together, on one soft panel. */
@Composable
internal fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().softPanel().padding(2.dp), content = content)
}

/** The raised look of a small button, for rows that take the press themselves. */
@Composable
internal fun SoftButtonFace(text: String) {
    val colors = tabSoftColors(patternSubdued = true)
    Box(
        Modifier.softFace(colors).padding(horizontal = 14.dp).heightIn(min = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

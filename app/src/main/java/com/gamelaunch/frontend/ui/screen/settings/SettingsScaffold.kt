package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamelaunch.frontend.ui.component.ButtonHint
import com.gamelaunch.frontend.ui.component.ButtonHintRow
import com.gamelaunch.frontend.ui.component.LocalUsingController
import com.gamelaunch.frontend.ui.component.SoftIconButton
import com.gamelaunch.frontend.ui.component.TopEdgeGap
import com.gamelaunch.frontend.ui.component.topCutoutPadding
import com.gamelaunch.frontend.ui.dualscreen.LocalSettingsHelp
import com.gamelaunch.frontend.ui.dualscreen.SettingsHelp
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import com.gamelaunch.frontend.ui.input.GamepadL1
import com.gamelaunch.frontend.ui.input.GamepadR1
import com.gamelaunch.frontend.ui.input.isControllerKey
import com.gamelaunch.frontend.ui.theme.AmbientBackground
import com.gamelaunch.frontend.ui.theme.ThemedScreen
import com.gamelaunch.frontend.ui.theme.tabSoftColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where a settings page is, and how L1 and R1 leave it for another category. */
internal class SettingsPlace(
    /** The page's category, or the last one opened on the page with the cards. */
    val category: SettingsCategory,
    /** Where B goes, for the button hints. */
    val backLabel: String,
    /** False while the page is on its way out, when it must not react to buttons any more. */
    val isCurrent: () -> Boolean,
    /** Null where L1 and R1 do nothing. */
    val openCategory: ((SettingsCategory) -> Unit)?,
)

internal val LocalSettingsPlace = staticCompositionLocalOf<SettingsPlace?> { null }


/**
 * The frame every settings page shares: a round back button and the title on the app's soft
 * background, the page itself, and the button hints. It also does the controller part. Up and Down
 * move through the rows and start over at either end, Left and Right change a value, A presses, B
 * goes back and L1 and R1 switch category. Coming back to a page returns to the row it was left on.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun SettingsDetailScaffold(
    title: String,
    onBack: (() -> Unit)?,
    snackbarHostState: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    /** False for pages that lay out (and scroll) their own content, like the cards and the theme editor. */
    scrollable: Boolean = true,
    /** What this page is for, shown on the other screen until a row has the highlight. */
    help: String? = null,
    showTheme: Boolean = false,
    /** The key of the row to start on. Without it, the one the page was left on. */
    startAt: String? = null,
    /** False while rows are still loading, so the highlight doesn't settle on one that then moves away. */
    ready: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val place = LocalSettingsPlace.current
    val focusManager = LocalFocusManager.current
    val inputMode = LocalInputModeManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusedAction = remember { mutableStateOf<(() -> Unit)?>(null) }
    val lastKey = rememberSaveable { mutableStateOf<String?>(null) }
    val page = remember {
        if (startAt != null) lastKey.value = startAt
        SettingsPageState(lastKey)
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val usingController by rememberUpdatedState(LocalUsingController.current)
    val view = LocalView.current
    val imeVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    val latestReady by rememberUpdatedState(ready)
    val latestOnBack by rememberUpdatedState(onBack)

    val frame = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    // The frame itself holds the focus until a row takes it, so that key presses arrive at all.
    var frameFocused by remember { mutableStateOf(false) }

    // Android drops the focus on a touch. Holding it in touch mode too means the first button press
    // after a touch lands somewhere.
    DisposableEffect(view) {
        val before = view.isFocusableInTouchMode
        view.isFocusableInTouchMode = true
        onDispose { view.isFocusableInTouchMode = before }
    }

    fun focusRow(): Boolean {
        inputMode.requestInputMode(InputMode.Keyboard)
        val last = page.requesters[page.lastKey]
        if (last != null && runCatching { last.requestFocus() }.isSuccess && !frameFocused) return true
        return focusManager.moveFocus(FocusDirection.Enter)
    }

    // Takes the focus when the page opens and whenever it was lost. A page with a keyboard or a dialog
    // over it is left alone.
    LaunchedEffect(Unit) {
        var waits = 0
        while (true) {
            if (place?.isCurrent?.invoke() != false && !imeVisible && view.hasWindowFocus()) {
                if (!hasFocus) runCatching { frame.requestFocus() }
                // With a controller the highlight is there from the start. The row to come back to can
                // take a moment to load.
                if (frameFocused && usingController && latestReady) {
                    if (page.lastKey == null || page.lastKey in page.requesters || waits++ > 5) focusRow()
                }
            }
            delay(100)
        }
    }

    val publish = LocalSettingsHelp.current
    val current = page.current
    val shown = remember(current, title, help, showTheme, place?.category) {
        SettingsHelp(
            icon = current?.icon ?: place?.category?.icon,
            title = current?.title ?: title,
            text = current?.help?.ifBlank { null } ?: help.orEmpty(),
            value = current?.value,
            showTheme = current?.showTheme ?: showTheme,
        )
    }
    LaunchedEffect(shown, publish) {
        if (place?.isCurrent?.invoke() != false) publish?.invoke(shown)
    }

    // Rows can appear above the highlighted one, such as a theme that was just downloaded.
    LaunchedEffect(scroll.maxValue) { if (page.current != null) page.showCurrent?.invoke() }

    fun move(direction: FocusDirection, repeat: Boolean) {
        if (focusManager.moveFocus(direction)) return
        val down = direction == FocusDirection.Down
        if (scrollable) {
            // Text or a picture past the last row (or above the first) still has to be seen.
            val left = if (down) scroll.maxValue - scroll.value else scroll.value
            if (left > 0) {
                scope.launch { scroll.animateScrollBy(minOf(left, scroll.viewportSize / 2) * if (down) 1f else -1f) }
                return
            }
        }
        // Held down it stops at the end. A new press starts over at the other one.
        if (repeat || !scrollable) return
        val other = if (down) FocusDirection.Up else FocusDirection.Down
        var steps = 0
        while (steps++ < 300 && focusManager.moveFocus(other)) Unit
    }

    // On a square screen the keyboard leaves little room. Save it for the field.
    val density = LocalDensity.current
    val tight = page.typing && with(density) { (view.height - WindowInsets.ime.getBottom(density)).toDp() } < 200.dp

    ThemedScreen {
        CompositionLocalProvider(LocalFocusedAction provides focusedAction, LocalSettingsPageState provides page) {
            Box(
                Modifier
                    .fillMaxSize()
                    .focusRequester(frame)
                    .onFocusChanged {
                        hasFocus = it.hasFocus
                        frameFocused = it.isFocused
                    }
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        // Sticks on some devices arrive as made-up key presses, which don't end touch mode.
                        if (event.type == KeyEventType.KeyDown && isControllerKey(event.key.nativeKeyCode)) {
                            inputMode.requestInputMode(InputMode.Keyboard)
                        }
                        false
                    }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                        if (place?.isCurrent?.invoke() == false) return@onKeyEvent true
                        val repeat = event.nativeKeyEvent.repeatCount > 0
                        when (event.key) {
                            GamepadB, Key.Back -> when {
                                imeVisible -> { keyboard?.hide(); true }
                                repeat -> true
                                else -> latestOnBack?.let { it(); true } ?: false
                            }
                            GamepadL1, GamepadR1 -> {
                                val openCategory = place?.openCategory
                                if (openCategory == null || imeVisible) return@onKeyEvent false
                                if (!repeat) openCategory(place.category.next(if (event.key == GamepadR1) 1 else -1))
                                true
                            }
                            Key.DirectionDown, Key.DirectionUp, Key.DirectionLeft, Key.DirectionRight,
                            GamepadA, Key.DirectionCenter, Key.Enter -> {
                                // Nothing has the highlight yet: the first press only shows it.
                                if (frameFocused) return@onKeyEvent focusRow()
                                when (event.key) {
                                    Key.DirectionDown -> { move(FocusDirection.Down, repeat); true }
                                    Key.DirectionUp -> { move(FocusDirection.Up, repeat); true }
                                    Key.DirectionLeft ->
                                        page.adjust?.let { it(-1); true } ?: focusManager.moveFocus(FocusDirection.Left)
                                    Key.DirectionRight ->
                                        page.adjust?.let { it(1); true } ?: focusManager.moveFocus(FocusDirection.Right)
                                    else -> focusedAction.value?.let { if (!repeat) it(); true } ?: false
                                }
                            }
                            else -> false
                        }
                    }
            ) {
                AmbientBackground(patternSubdued = true) {
                    // Only while typing: some devices report a keyboard at launch that isn't there.
                    Column(Modifier.fillMaxSize().then(if (page.typing) Modifier.imePadding() else Modifier).topCutoutPadding()) {
                        if (!tight) Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = TopEdgeGap).heightIn(min = 40.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            onBack?.let {
                                // B does this, so the highlight never has to go there.
                                SoftIconButton(
                                    Icons.AutoMirrored.Filled.ArrowBack, "Back", it,
                                    colors = tabSoftColors(patternSubdued = true), canFocus = false,
                                )
                            }
                            Text(
                                title,
                                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).semantics { heading() },
                            )
                            actions()
                        }
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                            Column(
                                if (scrollable) Modifier.fillMaxSize().focusGroup().verticalScroll(scroll)
                                else Modifier.fillMaxSize().focusGroup(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Column(
                                    if (scrollable) Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)
                                    else Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(9.dp),
                                    content = content,
                                )
                            }
                            if (snackbarHostState != null) {
                                SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter)) { Snackbar(it) }
                            }
                        }
                        // The keyboard takes the buttons, and leaves little room on a small screen.
                        if (!page.typing || !imeVisible) ButtonHintRow(settingsButtonHints(current, place?.openCategory != null, place?.backLabel.takeIf { onBack != null }), Modifier.padding(bottom = 2.dp))
                    }
                }
            }
        }
    }
}

internal fun settingsButtonHints(current: FocusedSetting?, hasCategories: Boolean, backLabel: String?): List<ButtonHint> = buildList {
    if (current != null) add(if (current.adjustable) ButtonHint("◀ ▶", "Change") else ButtonHint("A", current.action))
    if (hasCategories) add(ButtonHint("L1 R1", "Category"))
    if (backLabel != null) add(ButtonHint("B", backLabel))
}

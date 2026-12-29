package com.gamelaunch.frontend.ui.screen.search

import com.gamelaunch.frontend.ui.component.SoftIconButton
import com.gamelaunch.frontend.ui.component.SoftIconButtonGap
import com.gamelaunch.frontend.ui.component.SoftIconButtonSize
import com.gamelaunch.frontend.ui.component.rememberSoftColors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.ui.component.AsyncGameArtwork
import com.gamelaunch.frontend.ui.component.ButtonHint
import com.gamelaunch.frontend.ui.component.ButtonHintRow
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.FocusRing

/** What the controller buttons do in the search window. Keep in step with HomeRoute. */
internal fun searchButtonHints(state: SearchUiState, keyboardShown: Boolean): List<ButtonHint> = when {
    state.inResults -> listOf(ButtonHint("A", "Details"), ButtonHint("B", "Keyboard"), ButtonHint("X", "Close"))
    state.results.isNotEmpty() -> listOf(ButtonHint("A", "Results"), ButtonHint("B", "Close"))
    keyboardShown -> listOf(ButtonHint("B", "Close"))
    else -> listOf(ButtonHint("A", "Keyboard"), ButtonHint("B", "Close"))
}

/**
 * The search window, drawn over Home. Home's key handler drives it, so the results use tap gestures
 * and never take focus. Only the text field does, which is what brings up the Android keyboard.
 */
@Composable
internal fun GameSearchWindow(
    state: SearchUiState,
    media: Map<Long, GameMedia>,
    onQuery: (String) -> Unit,
    onTyping: () -> Unit,
    onResults: () -> Unit,
    onGame: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val close by rememberUpdatedState(onClose)
    val keyboard = LocalSoftwareKeyboardController.current
    val field = remember { FocusRequester() }
    val list = rememberLazyListState()
    // Taking the focus away from the field, which Home does for the results, also closes the keyboard.
    LaunchedEffect(state.inResults) {
        if (!state.inResults) {
            field.requestFocus()
            keyboard?.show()
        }
    }
    // Scrolling by touch means the player is done typing for now, so make room.
    val dragging by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragging) { if (dragging) keyboard?.hide() }
    val keyboardShown = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .zIndex(10f)
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { close() } }
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // On a square screen the keyboard leaves little room. Save it for the results.
        val tight = keyboardShown && maxHeight < 200.dp
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 16.dp),
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = if (tight) 2.dp else 8.dp)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .semantics { paneTitle = "Search" }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = if (tight) 4.dp else 10.dp, bottom = if (tight) 0.dp else 6.dp)) {
                SearchField(state.query, field, if (tight) SoftIconButtonSize else 44.dp, onQuery, onTyping, onResults, onClose)
                SearchResults(state, list, media, if (tight) 46.dp else 60.dp, onGame, Modifier.padding(vertical = if (tight) 3.dp else 6.dp).weight(1f).fillMaxWidth())
                if (!tight) ButtonHintRow(searchButtonHints(state, keyboardShown))
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    focus: FocusRequester,
    height: Dp,
    onQuery: (String) -> Unit,
    onTyping: () -> Unit,
    onResults: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Coming back from a game page starts with the text that was typed, and the cursor at its end.
    var value by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    if (value.text != query) value = TextFieldValue(query, TextRange(query.length))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .height(height)
                .clip(RoundedCornerShape(50))
                .background(scheme.surfaceContainerLowest)
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(50))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text("Search all your games", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = { value = it; onQuery(it.text) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(ElectricBlue),
                    keyboardOptions = KeyboardOptions(autoCorrect = false, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onResults() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Search all your games" }
                        .focusRequester(focus)
                        .onFocusChanged { if (it.isFocused) onTyping() },
                )
            }
        }
        // Never takes the focus, which would close the keyboard.
        SoftIconButton(
            Icons.Default.Close, "Close search", onClose, Modifier.padding(start = SoftIconButtonGap),
            colors = rememberSoftColors(scheme.surfaceContainerHigh), canFocus = false,
        )
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    list: LazyListState,
    media: Map<Long, GameMedia>,
    rowHeight: Dp,
    onGame: (Long) -> Unit,
    modifier: Modifier,
) {
    if (state.results.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            val message = when {
                state.query.isBlank() -> "Type a few letters of a game's name"
                state.settled -> "No games match “${state.query.trim()}”"
                else -> ""
            }
            Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        return
    }
    LaunchedEffect(state.resultIndex, state.results) { list.keepVisible(state.resultIndex) }
    val highlighted = if (state.inResults) state.resultIndex else -1
    LazyColumn(modifier.clip(RoundedCornerShape(14.dp)), list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(state.results, key = { _, game -> game.id }) { index, game ->
            ResultCard(game, media[game.id], index == highlighted, onGame, Modifier.fillMaxWidth().height(rowHeight))
        }
    }
}

/** Scrolls only when item [index] isn't fully on screen. */
private suspend fun LazyListState.keepVisible(index: Int) {
    val layout = layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
    val fits = item != null && item.offset >= layout.viewportStartOffset && item.offset + item.size <= layout.viewportEndOffset
    if (fits) return
    val size = item?.size ?: layout.visibleItemsInfo.firstOrNull()?.size ?: 0
    // Coming from above, bring it in at the far edge so the list moves by one, not by a screen.
    val below = layout.visibleItemsInfo.firstOrNull()?.let { index > it.index } ?: false
    animateScrollToItem(index, if (below) -(layout.viewportSize.height - size).coerceAtLeast(0) else 0)
}

@Composable
private fun ResultCard(
    game: Game,
    media: GameMedia?,
    focused: Boolean,
    onGame: (Long) -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val system = platformDisplayName(game.platformId)
    val frame = modifier
        .clip(shape)
        .background(if (focused) ElectricBlue.copy(alpha = 0.22f) else scheme.surfaceContainer)
        .then(if (focused) Modifier.border(2.5.dp, FocusRing, shape) else Modifier)
        .tapButton("${game.title}, $system") { onGame(game.id) }
        .padding(6.dp)
    val art = media?.effectiveBoxArt
    Row(frame, verticalAlignment = Alignment.CenterVertically) {
        AsyncGameArtwork(
            localPath = art,
            remoteUrl = art,
            contentDescription = null,
            packageName = game.romFilename.takeIf { game.platformId == "android" },
            modifier = Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(9.dp)),
        )
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Text(game.title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(system, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A button for touch and screen readers that never takes the controller's focus. */
@Composable
private fun Modifier.tapButton(name: String, onTap: () -> Unit): Modifier {
    val tap by rememberUpdatedState(onTap)
    return this
        .semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = name
            onClick { tap(); true }
        }
        .pointerInput(Unit) { detectTapGestures { tap() } }
}

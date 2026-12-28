package com.gamelaunch.frontend.ui.screen.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SpaceBar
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.ui.component.AsyncGameArtwork
import com.gamelaunch.frontend.ui.component.ButtonHint
import com.gamelaunch.frontend.ui.component.ButtonHintRow
import com.gamelaunch.frontend.ui.component.LocalUsingController
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.FocusRing

/** Results go above the letters on square and tall screens, and beside them on wide ones. */
internal fun searchIsStacked(screenWidthDp: Int, screenHeightDp: Int): Boolean =
    screenWidthDp < screenHeightDp * 1.2f

/** What the controller buttons do in the search window. Keep in step with HomeRoute. */
internal fun searchButtonHints(state: SearchUiState): List<ButtonHint> =
    if (state.inResults) listOf(ButtonHint("A", "Details"), ButtonHint("B", "Letters"), ButtonHint("X", "Close"))
    else if (state.query.isEmpty()) listOf(ButtonHint("A", "Type"), ButtonHint("B", "Close"))
    else listOf(ButtonHint("A", "Type"), ButtonHint("B", "Delete"), ButtonHint("Y", "Space"), ButtonHint("X", "Close"))

/**
 * The search window, drawn over Home. Home's key handler drives it, so its keys and results use tap
 * gestures and never take focus. The one exception is the text field, for a touch keyboard.
 */
@Composable
internal fun GameSearchWindow(
    state: SearchUiState,
    stacked: Boolean,
    media: Map<Long, GameMedia>,
    onPress: (SearchKey) -> Unit,
    onQuery: (String) -> Unit,
    onTyping: (Boolean) -> Unit,
    onGame: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val close by rememberUpdatedState(onClose)
    val usingController = LocalUsingController.current
    // The letter pad would only take room from the results while the normal keyboard is up.
    val touchKeyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(10f)
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { close() } }
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 16.dp),
            modifier = Modifier
                .widthIn(max = if (stacked) 560.dp else 860.dp)
                .heightIn(max = if (stacked) 620.dp else 460.dp)
                .fillMaxSize()
                .semantics { paneTitle = "Search" }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchField(state.query, onQuery, onTyping, onClose)
                if (touchKeyboard) {
                    SearchResults(state, false, media, onGame, Modifier.weight(1f).fillMaxWidth())
                } else if (stacked) {
                    SearchResults(state, true, media, onGame, Modifier.weight(1f).fillMaxWidth())
                    LetterPad(state, true, usingController, onPress, Modifier.fillMaxWidth().heightIn(max = 230.dp).weight(1.35f, fill = false))
                } else {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        LetterPad(state, false, usingController, onPress, Modifier.weight(0.44f).fillMaxHeight())
                        SearchResults(state, false, media, onGame, Modifier.weight(0.56f).fillMaxHeight())
                    }
                }
                if (!touchKeyboard) ButtonHintRow(searchButtonHints(state))
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onTyping: (Boolean) -> Unit, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    // The letter pad changes the text from outside, so keep the cursor at its end.
    var value by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    if (value.text != query) value = TextFieldValue(query, TextRange(query.length))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .height(44.dp)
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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Search all your games" }
                        .onFocusChanged { onTyping(it.isFocused) },
                )
            }
        }
        Box(
            Modifier.padding(start = 8.dp).size(44.dp).clip(CircleShape).tapButton("Close search", onClose),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Close, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(22.dp)) }
    }
}

@Composable
private fun LetterPad(
    state: SearchUiState,
    stacked: Boolean,
    usingController: Boolean,
    onPress: (SearchKey) -> Unit,
    modifier: Modifier,
) {
    val pad = remember(stacked) { letterPad(stacked) }
    val focused = state.focusedKey(stacked).takeIf { usingController }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        pad.forEach { keys ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                keys.forEach { key -> PadKey(key, key == focused, onPress, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun PadKey(key: SearchKey, focused: Boolean, onPress: (SearchKey) -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val content = if (focused) scheme.onPrimary else scheme.onSurface
    val name = when (key) {
        is SearchKey.Letter -> key.char.toString()
        SearchKey.Space -> "Space"
        SearchKey.Delete -> "Delete"
    }
    Box(
        modifier
            .clip(shape)
            .background(if (focused) scheme.primary else scheme.surfaceContainerHighest)
            .then(if (focused) Modifier.border(2.5.dp, FocusRing, shape) else Modifier)
            .tapButton(name) { onPress(key) },
        contentAlignment = Alignment.Center,
    ) {
        when (key) {
            is SearchKey.Letter -> Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = content, maxLines = 1)
            SearchKey.Space -> Icon(Icons.Default.SpaceBar, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
            SearchKey.Delete -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    stacked: Boolean,
    media: Map<Long, GameMedia>,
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
    val list = rememberLazyListState()
    LaunchedEffect(state.resultIndex, state.results) { list.keepVisible(state.resultIndex) }
    val highlighted = if (state.inResults) state.resultIndex else -1
    if (stacked) {
        LazyRow(modifier, list, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(state.results, key = { _, game -> game.id }) { index, game ->
                ResultCard(game, media[game.id], index == highlighted, true, onGame, Modifier.width(132.dp).fillMaxHeight())
            }
        }
    } else {
        LazyColumn(modifier, list, contentPadding = PaddingValues(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(state.results, key = { _, game -> game.id }) { index, game ->
                ResultCard(game, media[game.id], index == highlighted, false, onGame, Modifier.fillMaxWidth().height(60.dp))
            }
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
    val span = if (layout.orientation == Orientation.Horizontal) layout.viewportSize.width else layout.viewportSize.height
    animateScrollToItem(index, if (below) -(span - size).coerceAtLeast(0) else 0)
}

@Composable
private fun ResultCard(
    game: Game,
    media: GameMedia?,
    focused: Boolean,
    stacked: Boolean,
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
    val cover = @Composable { coverModifier: Modifier ->
        AsyncGameArtwork(
            localPath = art,
            remoteUrl = art,
            contentDescription = null,
            packageName = game.romFilename.takeIf { game.platformId == "android" },
            modifier = coverModifier.clip(RoundedCornerShape(9.dp)),
        )
    }
    val text = @Composable { lines: Int ->
        Text(game.title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = lines, overflow = TextOverflow.Ellipsis)
        Text(system, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (stacked) Column(frame) {
        cover(Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.padding(start = 2.dp, end = 2.dp, top = 4.dp)) { text(1) }
    } else Row(frame, verticalAlignment = Alignment.CenterVertically) {
        cover(Modifier.size(48.dp))
        Column(Modifier.padding(start = 10.dp).weight(1f)) { text(1) }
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

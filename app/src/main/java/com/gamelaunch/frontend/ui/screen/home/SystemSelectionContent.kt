package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import com.gamelaunch.frontend.ui.dualscreen.FanAction
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import com.gamelaunch.frontend.ui.theme.SoftColors
import com.gamelaunch.frontend.ui.theme.cardSoftColors
import com.gamelaunch.frontend.ui.theme.softCard
import com.gamelaunch.frontend.ui.theme.SoftCardCorner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.graphics.ColorFilter
import com.gamelaunch.frontend.ui.component.rememberTrimmedIcon
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamelaunch.frontend.ui.component.AsyncGameArtwork
import com.gamelaunch.frontend.ui.component.boxArtAspectRatio
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.ui.component.platformIcon
import com.gamelaunch.frontend.ui.component.platformPadIcon
import com.gamelaunch.frontend.ui.perf.IdleMotion
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.perf.rememberIdleMotion
import com.gamelaunch.frontend.ui.perf.rememberSelectionScale
import com.gamelaunch.frontend.ui.theme.BounceDurationMs
import com.gamelaunch.frontend.ui.theme.BounceEasing
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard

/** How much larger the selected system card is than the others. */
private const val SelectedCardScale = 1.16f

private val SystemCardGap = 16.dp

/** Times the list of systems is repeated to make the row a loop: more than anyone will scroll through. */
private const val SYSTEM_LAPS = 10_000

/** Whether [count] cards are enough to loop without the same system being on screen twice. */
internal fun systemsLoop(count: Int, card: Float, gap: Float, width: Float): Boolean =
    count > 1 && count * (card + gap) >= width + card

/** The place nearest to [from] that shows item [index] of a loop of [count] items. */
internal fun nearestLoopPosition(from: Int, index: Int, count: Int): Int {
    val forward = (index - from).mod(count)
    return if (forward <= count / 2) from + forward else from + forward - count
}

/** The item in the middle of the row, or null before it's laid out. */
private fun LazyListState.centerItemIndex(): Int? {
    val middle = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return layoutInfo.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - middle) }?.index
}

@Composable
fun SystemSelectionContent(
    platforms: List<String>,
    focusedIndex: Int,
    previewArt: List<String> = emptyList(),
    onSystemFocused: (String) -> Unit = {},
    onSystemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    // When false (dual-screen: the focused system's art shows on the top panel), hide the preview
    // fan here so the system carousel is the whole bottom panel.
    showPreviewArt: Boolean = true
) {
    SystemCarousel(platforms, focusedIndex, previewArt, onSystemFocused, onSystemClick, modifier, showPreviewArt)
}

@Composable
private fun SystemCarousel(
    platforms: List<String>,
    focusedIndex: Int,
    previewArt: List<String>,
    onSystemFocused: (String) -> Unit,
    onSystemClick: (String) -> Unit,
    modifier: Modifier,
    showPreviewArt: Boolean
) {
    val focused = platforms.getOrNull(focusedIndex)

    // Load the preview covers for whichever system is focused.
    LaunchedEffect(focused) { focused?.let(onSystemFocused) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Adapt to the screen's aspect ratio: derive the preview cover size and the carousel
        // card size from the actual space available, so the layout holds up on tall (3:4),
        // standard (4:3), square (1:1) and wide (16:9) displays instead of overflowing.
        val maxW = maxWidth
        val maxH = maxHeight
        val isWide = maxW > maxH

        // Carousel cards: normally a fraction of the shorter dimension. On dual-screen the fan lives
        // on the top panel, so the carousel is the whole bottom panel — grow the cards to fill it.
        val cardSize =
            if (showPreviewArt) (minOf(maxW, maxH) * 0.34f).coerceIn(108.dp, 150.dp)
            else (minOf(maxW, maxH) * 0.62f).coerceIn(150.dp, 320.dp)

        // The smallest screens: shorter cards and tighter gaps, so the covers above keep a usable size.
        val short = showPreviewArt && maxH < 220.dp
        val cardHeight = when {
            short -> (maxH * 0.52f).coerceIn(98.dp, cardSize)
            showPreviewArt -> cardSize
            // Leaves room for the selected card, which is larger, between the tabs and the button hints.
            else -> minOf(cardSize, ((maxH - 14.dp) / (SelectedCardScale + 0.012f)).coerceAtLeast(98.dp))
        }

        val cardColors = cardSoftColors()

        // The row is a loop: the first system follows the last one, whether you press or swipe. It's drawn
        // as many laps of the same list, starting in the middle one. When the cards are too few to fill
        // the row, a loop would show the same system twice, so there is one lap and only the selection
        // goes around.
        val count = platforms.size
        val sidePadding = if (isWide) 40.dp else 24.dp
        val loops = systemsLoop(count, cardSize.value, SystemCardGap.value, maxW.value)
        val laps = if (loops) SYSTEM_LAPS else 1
        val centerOffset = with(LocalDensity.current) { ((maxW - cardSize) / 2 - sidePadding).roundToPx() }
        // The place in the row the selection is at. Starts there too, so coming back to Home shows the
        // system you left from right away.
        val position = remember(count, loops) { mutableIntStateOf(count * (laps / 2) + focusedIndex) }
        val listState = remember(count, loops) { LazyListState(position.intValue, -centerOffset) }
        // After a swipe, the selection moves to the copy nearest to what is on screen, not back across it.
        val swiped = remember(listState) { mutableStateOf(false) }
        LaunchedEffect(listState) {
            listState.interactionSource.interactions.collect { if (it is DragInteraction.Start) swiped.value = true }
        }
        LaunchedEffect(listState, focusedIndex, centerOffset) {
            if (focusedIndex !in platforms.indices) return@LaunchedEffect
            position.intValue = if (loops) {
                val from = if (swiped.value) listState.centerItemIndex() ?: position.intValue else position.intValue
                nearestLoopPosition(from, focusedIndex, count)
            } else focusedIndex
            swiped.value = false
            listState.animateScrollToItem(position.intValue, -centerOffset)
        }

        Column(Modifier.fillMaxSize()) {

            // ── Preview (top): the fanned box art. On dual-screen it's rendered on the top panel
            // (see ArtworkPresentation) instead of here. ──
            if (showPreviewArt) {
                SystemPreviewFan(
                    previewArt        = previewArt,
                    focusedPlatformId = focused,
                    // On square screens the center cover would otherwise touch the tabs above it.
                    modifier          = Modifier.weight(1f).fillMaxWidth().padding(top = if (short) 6.dp else 12.dp)
                )
            }

            // ── System carousel ── small band at the bottom normally; the whole (centred) panel on
            // dual-screen so it fills the space the fan used to take.
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(SystemCardGap),
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (showPreviewArt) Modifier.fillMaxWidth().padding(bottom = if (short) 10.dp else 22.dp)
                           else Modifier.weight(1f).fillMaxWidth()
            ) {
                items(count * laps, key = { "${it / count}:${platforms[it % count]}" }) { index ->
                    val platformId = platforms[index % count]
                    SystemCard(
                        platformId = platformId,
                        isFocused = index % count == focusedIndex,
                        colors = cardColors,
                        modifier = Modifier.width(cardSize).height(cardHeight),
                        // Room for the widest and the tallest icons; each keeps its own shape within it.
                        iconSize = DpSize(cardSize * 0.58f, cardHeight * 0.48f),
                        nameSize = if (showPreviewArt) 12.sp else 14.sp,
                        onClick = { onSystemClick(platformId) }
                    )
                }
            }
        }
    }
}

/** Covers the fan shows at once. */
internal const val FAN_VISIBLE = 5

/** First index of the covers shown around [cursor]: centred on it, clamped at both ends. */
internal fun fanWindowStart(cursor: Int, size: Int): Int =
    (cursor - FAN_VISIBLE / 2).coerceAtLeast(0).coerceAtMost((size - FAN_VISIBLE).coerceAtLeast(0))

/**
 * The middle cover of the window shown around [cursor]. The fan starts there, and returns there
 * whenever the user moves up to it, so the centre card is the one selected and in front.
 */
internal fun fanCenterIndex(cursor: Int, size: Int): Int {
    if (size <= 0) return 0
    val start = fanWindowStart(cursor.coerceIn(0, size - 1), size)
    val shown = minOf(FAN_VISIBLE, size - start)
    return start + (shown - 1) / 2
}

/**
 * How far forward each of [shown] covers sits: the middle one in front and the rest further back
 * the further out they are. [picked] is the cover the user is on while they browse the fan, which
 * comes forward wherever it is; null when they aren't in the fan.
 */
internal fun fanLayer(index: Int, shown: Int, picked: Int?): Float = when (index) {
    picked -> shown + 2f
    (shown - 1) / 2 -> shown + 1f
    else -> shown - kotlin.math.abs(index - (shown - 1) / 2f)
}

/**
 * The signature fanned box-art preview for the focused system — covers rise from the bottom and fan
 * out, centre largest. Fills whatever box it's given: the preview band on single-screen, or the
 * whole top panel on dual-screen devices (via ArtworkPresentation).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SystemPreviewFan(
    previewArt: List<String>,
    focusedPlatformId: String?,
    modifier: Modifier = Modifier,
    selectedIndex: Int = 0,
    active: Boolean = false,
    selectedTitle: String? = null,
    onSelect: ((index: Int, action: FanAction) -> Unit)? = null,
    /** Applied to the covers only, not to the title under them. */
    coversModifier: Modifier = Modifier,
) {
    val cursor = selectedIndex.coerceIn(0, (previewArt.size - 1).coerceAtLeast(0))
    val currentCursor by rememberUpdatedState(cursor)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val dragStepPx = with(LocalDensity.current) { 56.dp.toPx() }
    val touchModifier = if (onSelect != null) Modifier.pointerInput(focusedPlatformId, previewArt.size) {
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onHorizontalDrag = { change, amount ->
                change.consume()
                dragged += amount
                val steps = (dragged / dragStepPx).toInt()
                if (steps != 0 && previewArt.isNotEmpty()) {
                    val next = (currentCursor - steps).coerceIn(0, previewArt.lastIndex)
                    currentOnSelect?.invoke(next, FanAction.SELECT)
                    dragged -= steps * dragStepPx
                }
            }
        )
    } else Modifier
    Box(modifier.then(touchModifier)) {
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(bottom = if (selectedTitle != null) 64.dp else 0.dp)
                .then(coversModifier),
            contentAlignment = Alignment.Center
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val start = fanWindowStart(cursor, previewArt.size)
            val covers = previewArt.drop(start).take(FAN_VISIBLE)
            val n = covers.size
            if (n > 0) {
                // Shape the fan cards like the focused system's real box art so covers aren't cropped.
                val coverAspect = boxArtAspectRatio(focusedPlatformId ?: "")
                // Fill most of the height; cap width for landscape boxes and shrink height to match.
                val coverHeight = (maxH * 0.84f).coerceIn(120.dp, 340.dp)
                val maxCoverW = maxW * 0.42f
                val coverH =
                    if (coverHeight * coverAspect > maxCoverW) maxCoverW / coverAspect else coverHeight
                // Spacing: offset each fan card by a fraction of the *cover's own width*, so the overlap
                // looks the same for narrow (vertical) and wide (landscape) box art. Then clamp so the
                // whole fan still fits the panel width regardless of aspect ratio.
                val coverW = coverH.value * coverAspect
                val idealSpread = coverW * 0.58f
                // Rotation around the point below each cover adds horizontal overhang.
                // Reserve it before fitting the spread, including the selected cover's enlargement.
                val rotationOverhang = coverH.value * 0.72f
                val fitSpread = if (n > 1) (maxW.value * 0.92f - coverW * 1.06f - rotationOverhang) / (n - 1) else idealSpread
                val spreadDp = idealSpread.coerceAtMost(fitSpread).coerceIn(26f, 150f)
                // one progress per cover-set; cards rise + fan as it goes 0 -> 1
                val progress = remember { Animatable(1f) }
                LaunchedEffect(focusedPlatformId) {
                    progress.snapTo(0f)
                    progress.animateTo(1f, tween(durationMillis = 640, easing = FastOutSlowInEasing))
                }
                // small hand-placed jitter so the fan doesn't look mechanical
                val jitter = listOf(-2.2f, 1.6f, -0.7f, 1.9f, -1.4f)
                covers.forEachIndexed { i, art ->
                    val selected = start + i == cursor
                    val rel = i - (n - 1) / 2f
                    val absRel = kotlin.math.abs(rel)
                    // stagger: centre leads, outer cards follow as it fans out
                    val stagger = 0.13f
                    val maxDelay = ((n - 1) / 2f) * stagger
                    val cp = ((progress.value - absRel * stagger) / (1f - maxDelay)).coerceIn(0f, 1f)
                    val perspective = if (active && selected) 1.06f else 1f - absRel * 0.08f   // centre card biggest -> depth
                    Box(
                        modifier = Modifier
                            .zIndex(fanLayer(i, n, picked = (cursor - start).takeIf { active }))
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 1.3f)
                                // fan opens out (rotation + horizontal spread) as the card rises
                                rotationZ = (rel * 7f + jitter[i % jitter.size]) * cp
                                translationX = rel * spreadDp.dp.toPx() * cp
                                // rise up from below to a slightly-lifted resting arc
                                val restY = (absRel * 10f - 12f).dp.toPx()
                                val startY = 130.dp.toPx()
                                translationY = startY + (restY - startY) * cp
                                scaleX = perspective
                                scaleY = perspective
                                alpha = (cp * 1.5f).coerceAtMost(1f)
                            }
                            .then(if (onSelect != null) Modifier.combinedClickable(
                                onClick = { onSelect(start + i, if (active && selected) FanAction.LAUNCH else FanAction.SELECT) },
                                onLongClick = { onSelect(start + i, FanAction.DETAILS) }
                            ) else Modifier)
                    ) {
                        AsyncGameArtwork(
                            localPath = art,
                            remoteUrl = art,
                            contentDescription = null,
                            modifier = Modifier
                                .height(coverH)
                                .aspectRatio(coverAspect)
                                .shadow(14.dp, RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                                .then(if (active && selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)
                        )
                    }
                }
            }
        }
        if (selectedTitle != null) {
            Column(Modifier.zIndex(1f).align(Alignment.BottomCenter).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    selectedTitle, style = MaterialTheme.typography.titleMedium,
                    // The top screen has no Surface to supply a text color, and the default is always black.
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val SoftCardShape = RoundedCornerShape(SoftCardCorner)

@Composable
private fun SystemCard(
    platformId: String,
    isFocused: Boolean,
    colors: SoftColors,
    modifier: Modifier,
    onClick: () -> Unit,
    iconSize: DpSize,
    nameSize: TextUnit
) {
    val scale = rememberSelectionScale(
        active = isFocused,
        activeScale = SelectedCardScale,
        fullSpec = tween(durationMillis = BounceDurationMs, easing = BounceEasing),
        label = "systemTileScale"
    )
    val reduceMotion = LocalReduceMotion.current
    val idle = if (isFocused && !reduceMotion) rememberIdleMotion() else IdleMotion.None

    ElevatedCard(
        onClick = onClick,
        shape = SoftCardShape,
        // The soft card is drawn by the modifier; this one is only its content and its tap area.
        colors = CardDefaults.elevatedCardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.elevatedCardElevation(0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier
            .zIndex(if (isFocused) 1f else 0f)
            .graphicsLayer {
                val pulse = if (isFocused) idle.breath * 0.012f else 0f
                scaleX = scale + pulse
                scaleY = scale + pulse
                rotationZ = if (isFocused) idle.tilt * 0.9f else 0f
                translationY = if (isFocused) idle.bob * 2.5.dp.toPx() else 0f
            }
            .softCard(colors, depth = 7.dp, selected = isFocused)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            val illustration = platformIcon(platformId)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Image(
                    painter = rememberTrimmedIcon(illustration ?: platformPadIcon(platformId)),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = if (illustration == null) ColorFilter.tint(colors.text) else null,
                    modifier = Modifier.size(iconSize)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = platformDisplayName(platformId),
                fontSize = nameSize,
                lineHeight = nameSize * 1.2f,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

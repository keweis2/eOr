package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.SoftColors
import com.gamelaunch.frontend.ui.theme.softPill
import kotlin.math.ceil

internal val TopTab.label: String
    get() = when (this) {
        TopTab.GAMES -> "Games"
        TopTab.FAVORITES -> "Favorites"
        TopTab.RECENTLY_PLAYED -> "Recent"
        TopTab.APPS -> "Apps"
        TopTab.RETROACHIEVEMENTS -> "Achievements"
        TopTab.FRIENDS -> "Friends"
    }

private val TopTab.icon: ImageVector
    get() = when (this) {
        TopTab.GAMES -> Icons.Default.SportsEsports
        TopTab.FAVORITES -> Icons.Default.Favorite
        TopTab.RECENTLY_PLAYED -> Icons.Default.History
        TopTab.APPS -> Icons.Default.Apps
        TopTab.RETROACHIEVEMENTS -> Icons.Default.EmojiEvents
        TopTab.FRIENDS -> Icons.Default.Group
    }

/** The tabs on Home: every one the player hasn't hidden in Settings, whatever the device. */
internal fun visibleHomeTabs(state: HomeUiState, showApps: Boolean): List<TopTab> = TopTab.entries.filter {
    when (it) {
        TopTab.GAMES -> true
        TopTab.FAVORITES -> state.showFavorites
        TopTab.RECENTLY_PLAYED -> state.showRecentlyPlayed
        TopTab.APPS -> showApps
        TopTab.RETROACHIEVEMENTS -> state.showRetroAchievements
        TopTab.FRIENDS -> state.showFriends
    }
}

// Tab bar measurements, in dp.
private const val TAB_GAP = 8f
private const val ICON_TAB_GAP = 5f
private const val TAB_SIDE_PAD = 14f
private const val TAB_ICON = 18f
private const val ICON_GAP = 6f
private const val ICON_TAB_MAX = 48f
private const val ICON_TAB_COMFORT = 34f
private const val ICON_TAB_MIN = 26f

/**
 * How wide each tab is, in dp.
 *
 * @property gap the space between two tabs.
 * @property named the tabs that show their name; the others show only an icon.
 * @property selectedIcon whether the selected tab has room for its icon too.
 */
internal data class TabBarFit(val widths: List<Float>, val gap: Float, val named: Set<Int>, val selectedIcon: Boolean)

/**
 * Fits every tab into [available] dp without scrolling. All names show when there's room; otherwise
 * only the selected tab keeps its name and the rest become icons, as narrow as they need to be.
 */
internal fun fitTabs(available: Float, nameWidths: List<Float>, selected: Int): TabBarFit {
    val count = nameWidths.size
    fun room(gap: Float) = available - gap * (count - 1).coerceAtLeast(0)
    fun full(i: Int) = nameWidths[i] + TAB_ICON + ICON_GAP + 2 * TAB_SIDE_PAD
    val all = nameWidths.indices.map(::full)
    if (all.sum() <= room(TAB_GAP)) return TabBarFit(all, TAB_GAP, nameWidths.indices.toSet(), true)

    val room = room(ICON_TAB_GAP)
    if (selected !in nameWidths.indices) {
        val each = (room / count).coerceAtMost(ICON_TAB_MAX)
        return TabBarFit(nameWidths.map { each }, ICON_TAB_GAP, emptySet(), true)
    }
    val others = count - 1
    // The selected tab gives up its icon before the other tabs get too narrow to tap comfortably.
    val withIcon = full(selected) + others * ICON_TAB_COMFORT <= room
    val wanted = if (withIcon) full(selected) else nameWidths[selected] + 2 * TAB_SIDE_PAD
    val selectedWidth = wanted.coerceAtMost(room - others * ICON_TAB_MIN)
    val iconWidth = if (others == 0) 0f else ((room - selectedWidth) / others).coerceAtMost(ICON_TAB_MAX)
    return TabBarFit(
        nameWidths.indices.map { if (it == selected) selectedWidth else iconWidth },
        ICON_TAB_GAP, setOf(selected), withIcon,
    )
}

/**
 * Home's tabs, centred at the bottom of the page: a raised pill for each tab, with the selected one
 * pushed in. They have the page's own colour; bold text and an accent dot mark the selected tab too,
 * because soft shadows alone are hard to see on a small screen.
 */
@Composable
internal fun HomeTabBar(
    tabs: List<TopTab>,
    selected: TopTab,
    colors: SoftColors,
    onSelect: (TopTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Bold, the widest a name gets, so nothing moves when the selection does.
    val nameWidths = remember(tabs, style, density) {
        tabs.map { tab ->
            with(density) { ceil(measurer.measure(tab.label, style.copy(fontWeight = FontWeight.Bold), maxLines = 1).size.width.toDp().value) + 1f }
        }
    }
    BoxWithConstraints(
        modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val selectedIndex = tabs.indexOf(selected)
        val fit = remember(maxWidth, nameWidths, selectedIndex) { fitTabs(maxWidth.value, nameWidths, selectedIndex) }
        Row(
            Modifier
                .height(48.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(fit.gap.dp),
        ) {
            tabs.forEachIndexed { index, tab ->
                SoftTab(
                    tab = tab,
                    selected = index == selectedIndex,
                    showName = index in fit.named,
                    showIcon = index != selectedIndex || fit.selectedIcon,
                    colors = colors,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.width(fit.widths[index].dp),
                )
            }
        }
    }
}

@Composable
private fun SoftTab(
    tab: TopTab,
    selected: Boolean,
    showName: Boolean,
    showIcon: Boolean,
    colors: SoftColors,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val pressed by animateFloatAsState(
        if (selected) 1f else 0f,
        if (LocalReduceMotion.current) snap() else tween(180),
        label = "tab",
    )
    // The touch area is the bar's full height; the pill inside it is a little shorter.
    Box(
        modifier
            .fillMaxHeight()
            // The controller switches tabs with L1 and R1. Its focus stays on the page above.
            .focusProperties { canFocus = false }
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { contentDescription = tab.label }
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().fillMaxHeight()
                .softPill(colors, depth = 3.dp, pressed = { pressed }),
            contentAlignment = Alignment.Center,
        ) {
            Row(Modifier.clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                if (showIcon) Icon(tab.icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(TAB_ICON.dp))
                if (showIcon && showName) Spacer(Modifier.width(ICON_GAP.dp))
                if (showName) Text(
                    tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) Box(
                Modifier.align(Alignment.BottomCenter).offset(y = (-3).dp).size(4.dp).background(ElectricBlue, CircleShape)
            )
        }
    }
}

package com.gamelaunch.frontend

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.gamelaunch.frontend.ui.screen.home.HomeUiState
import com.gamelaunch.frontend.ui.screen.home.TAB_GAP
import com.gamelaunch.frontend.ui.screen.home.TabBarFit
import com.gamelaunch.frontend.ui.screen.home.TopTab
import com.gamelaunch.frontend.ui.screen.home.fitTabs
import com.gamelaunch.frontend.ui.screen.home.visibleHomeTabs
import com.gamelaunch.frontend.ui.theme.brighter
import com.gamelaunch.frontend.ui.theme.softColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTabBarTest {

    // Roughly Games, Favorites, Recent, Apps, Achievements, Friends in bold label type.
    private val names = listOf(46f, 66f, 48f, 34f, 96f, 52f)
    private fun used(fit: TabBarFit) = fit.widths.sum() + TAB_GAP * (fit.widths.size - 1)

    @Test
    fun `every tab fits on every width, whichever is selected`() {
        for (screen in 300..1400 step 10) for (selected in names.indices) {
            val fit = fitTabs(screen - 20f, names, selected)
            assertEquals(6, fit.widths.size)
            assertTrue("$screen dp, tab $selected uses ${used(fit)}", used(fit) <= screen - 20f + 0.01f)
            assertTrue("$screen dp, tab $selected: ${fit.widths}", fit.widths.all { it >= 28f })
            assertTrue(fit.selectedName)
        }
    }

    @Test
    fun `beside the buttons of a small second screen, every tab fits and most show their name`() {
        // 427 dp wide, less the margins and three buttons.
        for (selected in names.indices) {
            val fit = fitTabs(251f, names, selected)
            assertTrue("tab $selected uses ${used(fit)}", used(fit) <= 251.01f && fit.widths.all { it >= 28f })
            assertEquals(selected != 4, fit.selectedName)
            assertTrue(fit.selectedName || fit.selectedIcon)
        }
    }

    @Test
    fun `the tabs are as compact on a wide screen as on a medium one`() {
        for (selected in names.indices) {
            val wide = fitTabs(1400f, names, selected)
            assertEquals(fitTabs(500f, names, selected), wide)
            assertTrue(wide.selectedIcon && wide.selectedName)
            wide.widths.forEachIndexed { i, width -> assertEquals(if (i == selected) names[i] + 52f else 48f, width, 0.01f) }
        }
    }

    @Test
    fun `only tabs hidden in Settings are left out`() {
        val all = HomeUiState(showFavorites = true, showRecentlyPlayed = true, showRetroAchievements = true, showFriends = true)
        assertEquals(TopTab.entries.toList(), visibleHomeTabs(all, showApps = true))
        assertEquals(
            listOf(TopTab.GAMES, TopTab.RECENTLY_PLAYED, TopTab.APPS, TopTab.RETROACHIEVEMENTS),
            visibleHomeTabs(all.copy(showFavorites = false, showFriends = false), showApps = true),
        )
    }

    @Test
    fun `text stays readable on any background`() {
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val page = Color(r, g, b)
            val lum = listOf(page.luminance(), softColors(page).text.luminance()).sorted()
            val contrast = (lum[1] + 0.05f) / (lum[0] + 0.05f)
            assertTrue("$r,$g,$b has contrast $contrast", contrast >= 4.5f)
        }
    }

    @Test
    fun `selected and other tabs stay readable on any background`() {
        fun contrast(a: Color, b: Color) = listOf(a.luminance(), b.luminance()).sorted().let { (it[1] + 0.05f) / (it[0] + 0.05f) }
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val page = Color(r, g, b)
            val colors = softColors(page)
            assertTrue("other $page", contrast(colors.quietText.compositeOver(page), page) >= 4.5f)
            assertTrue("selected $page", contrast(colors.text, colors.pressedTint.compositeOver(page)) >= 4.5f)
        }
    }

    @Test
    fun `the selected card's edge is brighter than the card`() {
        for (page in listOf(Color.Black, Color(0xFF111827), Color(0xFF5B9A6F), Color(0xFFEEF2F8))) {
            assertTrue("$page", brighter(page).luminance() > page.luminance())
        }
    }
}

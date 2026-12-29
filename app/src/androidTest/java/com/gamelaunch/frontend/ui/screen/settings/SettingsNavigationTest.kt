package com.gamelaunch.frontend.ui.screen.settings

import android.view.KeyEvent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.gamelaunch.frontend.MainActivity
import com.gamelaunch.frontend.data.preferences.AppDataStore
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource

/** Walks through the real Settings with a controller and by touch. */
class SettingsNavigationTest {
    @get:Rule(order = 0) val setup = object : ExternalResource() {
        override fun before() {
            // These journeys begin at Home, including on a fresh emulator installation.
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            runBlocking { AppDataStore(context).setFirstLaunchComplete() }
        }
    }
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun press(key: Int) {
        rule.runOnIdle {
            rule.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            rule.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        }
        rule.waitForIdle()
    }

    private fun waitFor(matcher: SemanticsMatcher) =
        rule.waitUntil(30_000) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun openCards() {
        waitFor(hasContentDescription("Settings"))
        press(KeyEvent.KEYCODE_BUTTON_START)
        waitFor(hasText("Look & Sound"))
    }

    /** A row only its own page has. */
    private val landmark = mapOf(
        SettingsCategory.LOOK to "Reduce effects",
        SettingsCategory.HOME to "System order",
        SettingsCategory.GAMES to "PC games",
        SettingsCategory.EMULATORS to "Obtainium",
        SettingsCategory.ARTWORK to "Cover style",
        SettingsCategory.SAVE_SYNC to "I already use Syncthing",
        SettingsCategory.PROFILE to "RetroAchievements",
        SettingsCategory.SYSTEM to "Locked Mode",
    )

    @Test fun everyCardFitsAndOpensItsPageByTouch() {
        openCards()
        SettingsCategory.entries.forEach { category ->
            rule.onNodeWithText(category.title).assertIsDisplayed().performClick()
            waitFor(hasText(landmark.getValue(category)))
            rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasText(SettingsCategory.entries.first { it != category }.title))
        }
    }

    @Test fun theControllerReachesEveryCategoryAndComesBackToItsCard() {
        openCards()
        waitFor(isFocused())
        press(KeyEvent.KEYCODE_BUTTON_A)
        var category = SettingsCategory.LOOK
        repeat(SettingsCategory.entries.size) {
            waitFor(hasText(landmark.getValue(category)))
            // Something always has the highlight, or the controller would be stuck.
            waitFor(isFocused())
            press(KeyEvent.KEYCODE_BUTTON_R1)
            category = category.next(1)
        }
        waitFor(hasText(landmark.getValue(SettingsCategory.LOOK)))
        press(KeyEvent.KEYCODE_BUTTON_L1)
        waitFor(hasText(landmark.getValue(SettingsCategory.SYSTEM)))
        press(KeyEvent.KEYCODE_BUTTON_B)
        waitFor(hasText(SettingsCategory.SYSTEM.title) and isFocused())
        rule.onNodeWithText(SettingsCategory.SYSTEM.title).assertIsFocused()
    }
}

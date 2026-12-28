package com.gamelaunch.frontend.ui.screen.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ScrollTabControlsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun primaryActionFollowsThePageState() {
        val controls = ScrollTabControls()
        val page = mutableStateOf("signed out")
        val calls = mutableListOf<String>()
        rule.setContent {
            when (page.value) {
                "signed out" -> controls.PrimaryAction("Set up") { calls += "settings" }
                "loaded" -> controls.PrimaryAction("Refresh") { calls += "refresh" }
            }
        }
        rule.runOnIdle { controls.primaryAction?.invoke(); page.value = "loaded" }
        rule.runOnIdle { controls.primaryAction?.invoke(); page.value = "loading" }
        rule.runOnIdle {
            assertEquals(listOf("settings", "refresh"), calls)
            assertNull(controls.primaryAction)
        }
    }
}

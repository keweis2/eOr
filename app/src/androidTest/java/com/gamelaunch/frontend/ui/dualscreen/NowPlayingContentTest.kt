package com.gamelaunch.frontend.ui.dualscreen

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.gamelaunch.frontend.ui.component.boxArtAspectRatio
import com.gamelaunch.frontend.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NowPlayingContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun picture_neverCoversTheText_andKeepsItsShape() {
        val platform = mutableStateOf("3ds")
        val panel = mutableStateOf(DpSize(640.dp, 480.dp))
        composeRule.setContent {
            AppTheme {
                NowPlayingContent(
                    NowPlayingGame(1L, "A game with quite a long title", platform.value, "/roms/game", 0L),
                    media = null, elapsedMs = 3_729_000L, previousPlaytimeMs = 7_200_000L,
                    modifier = Modifier.requiredSize(panel.value),
                )
            }
        }

        for (size in listOf(DpSize(480.dp, 480.dp), DpSize(640.dp, 480.dp), DpSize(800.dp, 480.dp), DpSize(960.dp, 540.dp))) {
            for (id in listOf("snes", "3ds", "nds", "gb", "wiiu", "psp", "3do")) {
                composeRule.runOnIdle { platform.value = id; panel.value = size }
                val art = composeRule.onNodeWithTag(NOW_PLAYING_ART_TAG).getUnclippedBoundsInRoot()
                val info = composeRule.onNodeWithTag(NOW_PLAYING_INFO_TAG).getUnclippedBoundsInRoot()
                assertTrue("$id on $size: picture ends at ${art.right}, text starts at ${info.left}", art.right < info.left)
                assertEquals("$id on $size", boxArtAspectRatio(id), art.width / art.height, 0.02f)
            }
        }
    }
}

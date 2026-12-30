package com.gamelaunch.frontend

import android.app.Application
import com.gamelaunch.frontend.launcher.DROIDDECK_PACKAGE
import com.gamelaunch.frontend.launcher.GAMEHUB_LITE_PACKAGE
import com.gamelaunch.frontend.launcher.GAMENATIVE_PACKAGE
import com.gamelaunch.frontend.launcher.GAMEPLAY_PACKAGE
import com.gamelaunch.frontend.launcher.pcGameLaunchIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class PcGameLaunchTest {

    @Test fun `DroidDeck gets an explicit intent with the id as text`() {
        val intent = pcGameLaunchIntent(DROIDDECK_PACKAGE, "steam:620")!!
        assertEquals("com.droiddeck.launcher.LAUNCH_GAME", intent.action)
        assertEquals("com.droiddeck.launcher.FrontEndActivity", intent.component!!.className)
        assertEquals("620", intent.getStringExtra("app_id"))
        assertEquals("STEAM", intent.getStringExtra("game_source"))
    }

    @Test fun `DroidDeck store games keep their full 64-bit id and store`() {
        val intent = pcGameLaunchIntent(DROIDDECK_PACKAGE, "steam:GOG:18446744073709551615")!!
        assertEquals("18446744073709551615", intent.getStringExtra("app_id"))
        assertEquals("GOG", intent.getStringExtra("game_source"))
    }

    @Test fun `GameNative still gets a number and can't take a DroidDeck id`() {
        val intent = pcGameLaunchIntent(GAMENATIVE_PACKAGE, "steam:EPIC:42")!!
        assertEquals("app.gamenative.LAUNCH_GAME", intent.action)
        assertEquals(GAMENATIVE_PACKAGE, intent.`package`)
        assertEquals(42, intent.getIntExtra("app_id", 0))
        assertEquals("EPIC", intent.getStringExtra("game_source"))
        assertNull(pcGameLaunchIntent(GAMENATIVE_PACKAGE, "steam:GOG:18446744073709551615"))
    }

    @Test fun `Gameplay takes the same call as GameNative`() {
        val intent = pcGameLaunchIntent(GAMEPLAY_PACKAGE, "steam:620")!!
        assertEquals("app.gameplay.LAUNCH_GAME", intent.action)
        assertEquals(620, intent.getIntExtra("app_id", 0))
    }

    @Test fun `GameHub Lite starts Steam games only`() {
        val intent = pcGameLaunchIntent(GAMEHUB_LITE_PACKAGE, "steam:620")!!
        assertEquals("620", intent.getStringExtra("steamAppId"))
        assertNull(pcGameLaunchIntent(GAMEHUB_LITE_PACKAGE, "steam:EPIC:42"))
    }

    @Test fun `apps without a per-game launch have no intent`() {
        assertNull(pcGameLaunchIntent("com.saber.gamehub", "steam:620"))
    }
}

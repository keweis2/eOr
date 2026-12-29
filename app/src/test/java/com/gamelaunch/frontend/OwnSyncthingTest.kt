package com.gamelaunch.frontend

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.gamelaunch.frontend.data.sync.OwnSyncthingApp
import com.gamelaunch.frontend.data.sync.RunConditions
import com.gamelaunch.frontend.data.sync.SyncEngineManager
import com.gamelaunch.frontend.data.sync.SyncthingController
import com.gamelaunch.frontend.data.sync.SyncthingService
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class OwnSyncthingTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val app = shadowOf(RuntimeEnvironment.getApplication())
    private val saveSync = MutableStateFlow(false)
    private val friends = MutableStateFlow(false)
    private val own = MutableStateFlow(false)
    private val controller = mock<SyncthingController>()
    private lateinit var manager: SyncEngineManager

    @Before fun setUp() {
        val settings = mock<SettingsRepository>()
        whenever(settings.saveSyncEnabled).thenReturn(saveSync)
        whenever(settings.friendsEnabled).thenReturn(friends)
        whenever(settings.usesOwnSyncthing).thenReturn(own)
        whenever(controller.isSupported()).thenReturn(true)
        wheneverBlocking { controller.awaitDeviceId(any()) }.thenReturn("ME")
        wheneverBlocking { controller.setSaveFoldersPaused(any()) }.thenReturn(true)
        whenever(settings.syncWifiOnly).thenReturn(MutableStateFlow(false))
        whenever(settings.syncChargingOnly).thenReturn(MutableStateFlow(false))
        manager = SyncEngineManager(context, settings, controller, OwnSyncthingApp(context), RunConditions(context))
    }

    @Test fun `the player's app is only asked to run when they chose that and Android allows it`() = runBlocking {
        manager.askOwnSyncthing()
        assertTrue(app.broadcastIntents.isEmpty())

        own.value = true
        manager.askOwnSyncthing()
        assertTrue("must not crash an app that Android won't let start", app.broadcastIntents.isEmpty())

        shadowOf(context.getSystemService(PowerManager::class.java))
            .setIgnoringBatteryOptimizations("com.github.catfriend1.syncthingfork", true)
        manager.askOwnSyncthing()
        val sent = app.broadcastIntents.single()
        assertEquals("com.github.catfriend1.syncthingfork.action.FOLLOW", sent.action)
        assertEquals("com.github.catfriend1.syncthingfork", sent.`package`)
        assertTrue(sent.flags and Intent.FLAG_INCLUDE_STOPPED_PACKAGES != 0)
    }

    @Test fun `eOr's engine stays off for saves when the player uses their own app`() = runBlocking {
        own.value = true
        saveSync.value = true // shouldn't happen, but must still never sync the same saves twice
        manager.refresh()
        assertNull(app.nextStartedService)
        verifyBlocking(controller, never()) { setSaveFoldersPaused(any()) }
    }

    @Test fun `Friends keeps the engine running with the save folders paused`() = runBlocking {
        friends.value = true
        own.value = true
        manager.refresh()
        val start = app.nextStartedService
        assertNotNull(start)
        assertEquals(SyncthingService::class.java.name, start.component?.className)
        assertFalse(start.getBooleanExtra("sync_saves", true))
        verifyBlocking(controller) { setSaveFoldersPaused(true) }
    }

    @Test fun `Save Sync runs the engine with the save folders active`() = runBlocking {
        saveSync.value = true
        manager.refresh()
        assertTrue(app.nextStartedService.getBooleanExtra("sync_saves", false))
        verifyBlocking(controller) { setSaveFoldersPaused(false) }
    }

    @Test fun `pausing in the config touches only save folders`() {
        fun config(savesPaused: Boolean) = """
            <configuration version="37">
                <folder id="eor-ppsspp-savedata" label="PPSSPP SAVEDATA" path="/storage/emulated/0/PSP/SAVEDATA">
                    <device id="AAA" introducedBy=""></device>
                    <paused>$savesPaused</paused>
                </folder>
                <folder id="friendsync-AAA" label="eOr profile" path="/data/x">
                    <paused>false</paused>
                </folder>
                <folder id="eor-retroarch-saves" label="RetroArch saves" path="/storage/emulated/0/RetroArch/saves">
                    <paused>$savesPaused</paused>
                </folder>
                <device id="AAA" name="eOr device"><paused>false</paused></device>
            </configuration>
        """.trimIndent()
        assertEquals(config(true), SyncthingController.withSaveFoldersPaused(config(false), paused = true))
        assertEquals(config(false), SyncthingController.withSaveFoldersPaused(config(true), paused = false))
        assertEquals(config(true), SyncthingController.withSaveFoldersPaused(config(true), paused = true))
    }

    @Test fun `eOr's engine listens on its own port, once`() {
        val changed = SyncthingController.withOwnListenPort("<options><listenAddress>default</listenAddress></options>")
        assertTrue("tcp://0.0.0.0:22384" in changed && "quic://0.0.0.0:22384" in changed)
        assertTrue("dynamic+https://relays.syncthing.net/endpoint" in changed)
        assertFalse("default" in changed)
        assertEquals(changed, SyncthingController.withOwnListenPort(changed))
    }
}

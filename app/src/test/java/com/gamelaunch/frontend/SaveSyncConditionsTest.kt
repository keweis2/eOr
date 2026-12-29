package com.gamelaunch.frontend

import android.app.Application
import android.content.Context
import com.gamelaunch.frontend.data.sync.OwnSyncthingApp
import com.gamelaunch.frontend.data.sync.RunConditions
import com.gamelaunch.frontend.data.sync.SyncEngineManager
import com.gamelaunch.frontend.data.sync.SyncthingController
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** "Only sync on Wi-Fi" and "Only sync while charging" hold for a sync that's already running. */
@OptIn(ExperimentalCoroutinesApi::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class SaveSyncConditionsTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val app = shadowOf(RuntimeEnvironment.getApplication())
    private val saveSync = MutableStateFlow(true)
    private val friends = MutableStateFlow(false)
    private val wifiOnly = MutableStateFlow(true)
    private val chargingOnly = MutableStateFlow(false)
    private val changes = MutableSharedFlow<Unit>()
    private val conditions = spy(RunConditions(context))
    private val controller = mock<SyncthingController>()
    private lateinit var manager: SyncEngineManager

    private fun conditionsAre(wifi: Boolean, charging: Boolean) {
        doReturn(wifi).whenever(conditions).isOnWifi()
        doReturn(charging).whenever(conditions).isCharging()
    }

    @Before fun setUp() {
        val settings = mock<SettingsRepository>()
        whenever(settings.saveSyncEnabled).thenReturn(saveSync)
        whenever(settings.friendsEnabled).thenReturn(friends)
        whenever(settings.usesOwnSyncthing).thenReturn(MutableStateFlow(false))
        whenever(settings.syncWifiOnly).thenReturn(wifiOnly)
        whenever(settings.syncChargingOnly).thenReturn(chargingOnly)
        whenever(controller.isSupported()).thenReturn(true)
        wheneverBlocking { controller.awaitDeviceId(any()) }.thenReturn("ME")
        wheneverBlocking { controller.setSaveFoldersPaused(any()) }.thenReturn(true)
        doReturn(changes).whenever(conditions).changes()
        conditionsAre(wifi = true, charging = false)
        manager = SyncEngineManager(context, settings, controller, OwnSyncthingApp(context), conditions)
    }

    @Test fun `without Wi-Fi the service waits with the engine off`() = runBlocking {
        conditionsAre(wifi = false, charging = true)
        manager.refresh()
        val start = app.nextStartedService
        assertFalse(start.getBooleanExtra("run_engine", true))
        assertEquals("Waiting for Wi-Fi", start.getStringExtra("waiting_for"))
        verifyBlocking(controller, never()) { setSaveFoldersPaused(any()) }

        conditionsAre(wifi = true, charging = true)
        manager.refresh()
        assertTrue(app.nextStartedService.getBooleanExtra("run_engine", false))
        verifyBlocking(controller) { setSaveFoldersPaused(false) }
    }

    @Test fun `opening the page or Friends can't start save syncing early`() = runBlocking {
        conditionsAre(wifi = false, charging = true)
        manager.ensureRunning()
        assertFalse(app.nextStartedService.getBooleanExtra("run_engine", true))
    }

    @Test fun `Friends keeps the engine while saves wait, with the save folders paused`() = runBlocking {
        friends.value = true
        conditionsAre(wifi = false, charging = true)
        manager.refresh()
        val start = app.nextStartedService
        assertTrue(start.getBooleanExtra("run_engine", false))
        assertFalse(start.getBooleanExtra("sync_saves", true))
        verifyBlocking(controller) { setSaveFoldersPaused(true) }
    }

    @Test fun `the conditions don't matter when neither setting is on or Save Sync is off`() = runBlocking {
        conditionsAre(wifi = false, charging = false)
        wifiOnly.value = false
        manager.refresh()
        assertTrue(app.nextStartedService.getBooleanExtra("sync_saves", false))

        wifiOnly.value = true
        saveSync.value = false
        manager.refresh()
        assertEquals(null, app.nextStartedService)
    }

    @Test fun `losing Wi-Fi, the charger or changing a setting gives a new plan, once`() = runTest {
        val seen = mutableListOf<String?>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            manager.plans.collect { seen += it.waitingFor }
        }
        conditionsAre(wifi = false, charging = false)
        changes.emit(Unit)
        changes.emit(Unit)
        conditionsAre(wifi = true, charging = false)
        changes.emit(Unit)
        chargingOnly.value = true
        conditionsAre(wifi = true, charging = true)
        changes.emit(Unit)
        job.cancel()
        assertEquals(listOf(null, "Waiting for Wi-Fi", null, "Waiting until charging", null), seen)
    }
}

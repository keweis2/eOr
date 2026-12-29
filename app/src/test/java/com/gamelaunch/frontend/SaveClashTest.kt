package com.gamelaunch.frontend

import android.app.Application
import com.gamelaunch.frontend.data.sync.ConflictFile
import com.gamelaunch.frontend.data.sync.OwnSyncthingApp
import com.gamelaunch.frontend.data.sync.RunConditions
import com.gamelaunch.frontend.data.sync.SaveFilesManager
import com.gamelaunch.frontend.data.sync.SyncEngineManager
import com.gamelaunch.frontend.data.sync.SyncthingController
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.ui.screen.settings.SaveSyncViewModel
import com.gamelaunch.frontend.launcher.PackageManagerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** A save that clashes while the Save Sync page is open shows up there by itself. */
@OptIn(ExperimentalCoroutinesApi::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class SaveClashTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val files = mock<SaveFilesManager>()
    private val clash = ConflictFile("/saves/a.sync-conflict-1.srm", "a.sync-conflict-1.srm", "RetroArch saves")

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun viewModel(own: Boolean): SaveSyncViewModel {
        val settings = mock<SettingsRepository>()
        whenever(settings.saveSyncEnabled).thenReturn(MutableStateFlow(true))
        whenever(settings.syncWifiOnly).thenReturn(MutableStateFlow(false))
        whenever(settings.syncChargingOnly).thenReturn(MutableStateFlow(false))
        whenever(settings.usesOwnSyncthing).thenReturn(MutableStateFlow(own))
        val controller = mock<SyncthingController>()
        whenever(controller.isSupported()).thenReturn(true)
        val engine = mock<SyncEngineManager>()
        whenever(engine.plans).thenReturn(emptyFlow())
        val context = RuntimeEnvironment.getApplication()
        val vm = SaveSyncViewModel(
            context, mock<PackageManagerHelper>(), settings, controller, files, engine, RunConditions(context), OwnSyncthingApp(context),
        )
        vm.uiState.first { !it.loading }
        return vm
    }

    @Test fun `a new clash appears while the page is open, and goes when it is settled`() = runTest(dispatcher) {
        whenever(files.findConflicts(any())).thenReturn(emptyList(), listOf(clash), emptyList())
        val vm = viewModel(own = false)
        val watching = launch { vm.watchConflicts() }
        advanceTimeBy(5_100)
        assertEquals(emptyList<ConflictFile>(), vm.uiState.value.conflicts)
        vm.uiState.first { it.conflicts == listOf(clash) }
        vm.uiState.first { it.conflicts.isEmpty() }
        watching.cancel()
    }

    @Test fun `eOr leaves the folders of a player's own Syncthing alone`() = runTest(dispatcher) {
        val vm = viewModel(own = true)
        val watching = launch { vm.watchConflicts() }
        advanceTimeBy(30_000)
        verify(files, never()).findConflicts(any())
        watching.cancel()
    }
}

package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.db.dao.EmulatorMappingDao
import com.gamelaunch.frontend.data.db.entity.EmulatorMappingEntity
import com.gamelaunch.frontend.data.repository.EmulatorRepositoryImpl
import com.gamelaunch.frontend.domain.model.InstalledEmulator
import com.gamelaunch.frontend.domain.platform.BuiltInEmulators
import com.gamelaunch.frontend.launcher.PackageManagerHelper
import com.gamelaunch.frontend.ui.screen.settings.EmulatorConfigViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ReplaceUninstalledEmulatorTest {

    private val retroArch = "com.retroarch.aarch64"
    private val duckStation = "com.github.stenzek.duckstation"

    private val dao: EmulatorMappingDao = mock()
    private val packages: PackageManagerHelper = mock()
    private val repo = EmulatorRepositoryImpl(dao, packages)

    /** PS1 was deliberately set to RetroArch although DuckStation would be the automatic pick. */
    private val manualPick = EmulatorMappingEntity(
        id = 1, platformId = "ps1", packageName = retroArch,
        isRetroArch = true, retroArchCore = "swanstation_libretro.so"
    )
    /** Snes9x EX+ was chosen for SNES and has since been uninstalled. */
    private val uninstalled = EmulatorMappingEntity(
        id = 2, platformId = "snes", packageName = "com.explusalpha.Snes9xEmu"
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun device(vararg installed: String) {
        whenever(packages.platformEmulatorPriority).thenReturn(BuiltInEmulators.PLATFORM_EMULATOR_PRIORITY)
        whenever(packages.retroArchPackages).thenReturn(BuiltInEmulators.RETROARCH_PACKAGES)
        whenever(packages.getInstalledEmulators()).thenReturn(installed.map { InstalledEmulator(it, it) })
        installed.forEach { whenever(packages.isPackageInstalled(it)).thenReturn(true) }
        whenever(dao.getMappingForPlatform("ps1")).thenReturn(manualPick)
        whenever(dao.getMappingForPlatform("snes")).thenReturn(uninstalled)
        whenever(dao.getAllMappings()).thenReturn(flowOf(listOf(manualPick, uninstalled)))
    }

    private val replacement = uninstalled.copy(
        packageName = retroArch, isRetroArch = true, retroArchCore = "snes9x_libretro.so"
    )

    @Test fun `only the system with the missing emulator changes`() = runTest {
        device(retroArch, duckStation)
        assertEquals(1, repo.replaceUninstalled())
        verify(dao).upsertMapping(replacement)
        verify(dao, times(1)).upsertMapping(any())
    }

    @Test fun `opening Configure Emulators keeps manual picks`() = runTest {
        device(retroArch, duckStation)
        EmulatorConfigViewModel(repo)
        verify(dao).upsertMapping(replacement)
        verify(dao, times(1)).upsertMapping(any())
    }

    @Test fun `the choice is kept when nothing installed can take over`() = runTest {
        device(duckStation)
        whenever(packages.isPackageInstalled(retroArch)).thenReturn(true)
        assertEquals(0, repo.replaceUninstalled())
        verify(dao, never()).upsertMapping(any())
    }
}

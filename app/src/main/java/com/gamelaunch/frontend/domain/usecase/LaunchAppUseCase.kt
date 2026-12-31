package com.gamelaunch.frontend.domain.usecase

import com.gamelaunch.frontend.domain.lockedmode.LockedModeAppRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.launcher.LaunchScreen
import com.gamelaunch.frontend.launcher.PackageManagerHelper
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Opens an app on the screen chosen in the two-screen settings, the same choice games follow. */
class LaunchAppUseCase @Inject constructor(
    private val lockedModeRepository: LockedModeRepository,
    private val lockedModeAppRepository: LockedModeAppRepository,
    private val packageManagerHelper: PackageManagerHelper,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(packageName: String): Result<Unit> = runCatching {
        if (lockedModeRepository.isLocked() && !lockedModeAppRepository.isAllowed(packageName)) {
            error("Unlock eOr to open this app.")
        }
        val screen = if (settingsRepository.gameLaunchOnTop.first()) LaunchScreen.TOP else LaunchScreen.BOTTOM
        check(packageManagerHelper.launchApp(packageName, screen)) { "This app didn't open. Try again, or check that it's still installed." }
    }
}

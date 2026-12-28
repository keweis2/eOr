package com.gamelaunch.frontend.domain.usecase

import com.gamelaunch.frontend.domain.lockedmode.LockedModeAppRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.launcher.LaunchScreen
import com.gamelaunch.frontend.launcher.PackageManagerHelper
import javax.inject.Inject

class LaunchAppUseCase @Inject constructor(
    private val lockedModeRepository: LockedModeRepository,
    private val lockedModeAppRepository: LockedModeAppRepository,
    private val packageManagerHelper: PackageManagerHelper
) {
    suspend operator fun invoke(packageName: String, screen: LaunchScreen = LaunchScreen.BOTTOM): Result<Unit> = runCatching {
        if (lockedModeRepository.isLocked() && !lockedModeAppRepository.isAllowed(packageName)) {
            error("Unlock eOr to open this app.")
        }
        check(packageManagerHelper.launchApp(packageName, screen)) { "This app didn't open. Try again, or check that it's still installed." }
    }
}

package com.gamelaunch.frontend.domain.usecase

import com.gamelaunch.frontend.data.audio.Haptics
import com.gamelaunch.frontend.data.audio.UiSound
import com.gamelaunch.frontend.data.audio.UiSounds
import com.gamelaunch.frontend.data.playtime.PlaySessionTracker
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.repository.FriendRepository
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.launcher.EmulatorLauncher
import com.gamelaunch.frontend.launcher.LaunchException
import com.gamelaunch.frontend.ui.launch.LaunchAnimation
import javax.inject.Inject

class LaunchGameUseCase @Inject constructor(
    private val emulatorLauncher: EmulatorLauncher,
    private val gameRepository: GameRepository,
    private val friendRepository: FriendRepository,
    private val lockedModeRepository: LockedModeRepository,
    private val playSessionTracker: PlaySessionTracker,
    private val haptics: Haptics,
    private val sounds: UiSounds,
    private val launchAnimation: LaunchAnimation,
) {
    suspend operator fun invoke(game: Game): Result<Unit> {
        if (lockedModeRepository.isLocked()) {
            val persisted = gameRepository.getGameById(game.id)
            if (persisted == null || !persisted.isAvailableInLockedMode) {
                return Result.failure(LaunchException.NotAllowedWhileLocked())
            }
        }
        // Before the launch: Android ignores vibration from an app that is already in the background.
        sounds.play(UiSound.PLAY)
        haptics.play()
        var started = false
        val result = try {
            launchAnimation.play(game)
            emulatorLauncher.launch(game).also { started = it.isSuccess }
        } finally {
            // Once a game has started, the cover stays until the game is on top of it.
            if (!started) launchAnimation.clear()
        }
        if (result.isSuccess) {
            gameRepository.recordPlay(game.id)
            runCatching { playSessionTracker.onGameLaunched(game) }
            // Refresh the profile we share with friends (no-op when Friends is disabled).
            runCatching { friendRepository.publishMyProfile() }
        } else {
            sounds.launchFailed()
        }
        return result
    }
}

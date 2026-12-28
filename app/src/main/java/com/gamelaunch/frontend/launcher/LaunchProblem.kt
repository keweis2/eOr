package com.gamelaunch.frontend.launcher

import com.gamelaunch.frontend.domain.model.Game

/** Why a game didn't start. Messages for players come from [launchProblem], never from here. */
sealed class LaunchException(cause: Throwable? = null) : Exception(cause) {
    class NoEmulator : LaunchException()
    class EmulatorMissing(cause: Throwable?) : LaunchException(cause)
    class AppMissing : LaunchException()
    class NotAllowedWhileLocked : LaunchException()
}

/** A failed launch in plain words. With [platformId], choosing an emulator for it is the fix. */
data class LaunchProblem(val title: String, val text: String, val platformId: String? = null)

/** Describes [error] without package names or system ids. [systemName] is the name players know. */
fun launchProblem(game: Game, error: Throwable, systemName: String): LaunchProblem = when {
    error is LaunchException.NoEmulator -> LaunchProblem(
        "No emulator set up for $systemName yet",
        "Choose one, and ${game.title} will be ready to play.",
        game.platformId,
    )
    error is LaunchException.EmulatorMissing -> LaunchProblem(
        "The emulator for $systemName isn't installed",
        "Install it again, or choose a different one.",
        game.platformId,
    )
    error is LaunchException.AppMissing -> LaunchProblem(
        "${game.title} isn't installed",
        "Install it again to play it from here.",
    )
    error is LaunchException.NotAllowedWhileLocked -> LaunchProblem(
        "${game.title} is locked",
        "Unlock eOr to play it.",
    )
    game.romPath.startsWith("package:") -> LaunchProblem(
        "${game.title} didn't open",
        "Try again, or open it from your device's app list.",
    )
    else -> LaunchProblem(
        "${game.title} didn't start",
        "The emulator for $systemName didn't open. Try again, or choose a different one.",
        game.platformId,
    )
}

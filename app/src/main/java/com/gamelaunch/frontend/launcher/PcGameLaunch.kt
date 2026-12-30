package com.gamelaunch.frontend.launcher

import android.content.Intent

const val GAMENATIVE_PACKAGE = "app.gamenative"
const val GAMEPLAY_PACKAGE = "app.gameplay"
const val GAMEHUB_LITE_PACKAGE = "gamehub.lite"
const val DROIDDECK_PACKAGE = "com.droiddeck.launcher"

/**
 * Intent that starts one PC game (romPath "steam:<id>" or "steam:<SOURCE>:<id>") directly in [pkg],
 * or null when that app has no known per-game launch or can't use the id.
 */
internal fun pcGameLaunchIntent(pkg: String, romPath: String): Intent? {
    val parts = romPath.removePrefix("steam:").split(":")
    val id = parts.last()
    val source = if (parts.size >= 2) parts.first() else "STEAM"
    val intent = when (pkg) {
        // GameNative reads app_id as an Int only.
        GAMENATIVE_PACKAGE -> id.toIntOrNull()?.let {
            Intent("app.gamenative.LAUNCH_GAME").setPackage(pkg).putExtra("app_id", it)
        }
        // A GameNative fork with the same contract under its own name.
        GAMEPLAY_PACKAGE -> id.toIntOrNull()?.let {
            Intent("app.gameplay.LAUNCH_GAME").setPackage(pkg).putExtra("app_id", it)
        }
        // Knows Steam ids only.
        GAMEHUB_LITE_PACKAGE -> id.toIntOrNull()?.takeIf { source == "STEAM" }?.let {
            Intent("gamehub.lite.LAUNCH_GAME")
                .setClassName(pkg, "com.xj.landscape.launcher.ui.gamedetail.GameDetailActivity")
                .putExtra("steamAppId", id)
                .putExtra("autoStartGame", true)
        }
        // DroidDeck's own ids (other stores, added games) are unsigned 64-bit, so it takes a string.
        // Its launcher-icon alias (.MainActivity) can be disabled; FrontEndActivity never is.
        // Contract: docs/frontend-integration.md in the DroidDeck repo.
        DROIDDECK_PACKAGE -> id.toULongOrNull()?.let {
            Intent("com.droiddeck.launcher.LAUNCH_GAME")
                .setClassName(pkg, "com.droiddeck.launcher.FrontEndActivity")
                .putExtra("app_id", id)
        }
        else -> null
    }
    return intent?.putExtra("game_source", source)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

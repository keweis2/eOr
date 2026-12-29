package com.gamelaunch.frontend.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The player's own Syncthing-Fork app (https://github.com/researchxxl/syncthing-android), for people
 * who already sync their saves with it. eOr only asks it to run; it never touches its folders and
 * can't see whether a sync has finished.
 */
@Singleton
class OwnSyncthingApp @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun isInstalled(): Boolean =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    /**
     * Android 12+ lets the app start from our request only while battery optimization is off for it.
     * Otherwise it would crash on every request, so we must not send one.
     */
    fun canBeAsked(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(PACKAGE) == true

    /**
     * Ask the app to run by its own rules. FOLLOW rather than START: START would keep it running
     * from then on, ignoring limits the player set there such as Wi-Fi only. The app ignores this
     * unless "Service Control by Broadcast" is on, and doesn't answer either way.
     */
    fun askToRun() {
        if (!canBeAsked()) return
        runCatching {
            context.sendBroadcast(
                Intent("$PACKAGE.action.FOLLOW")
                    .setPackage(PACKAGE)
                    .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            )
        }.onFailure { Log.w(TAG, "Couldn't ask Syncthing-Fork to run: ${it.message}") }
    }

    /** Ask it to run, then wait a little for its engine to come up. */
    suspend fun askAndWaitUntilRunning(): Boolean {
        askToRun()
        repeat(20) {
            if (isRunning()) return true
            delay(500)
        }
        return false
    }

    /** Whether something answers on Syncthing's default local port (eOr's own engine uses another). */
    private suspend fun isRunning(): Boolean = withContext(Dispatchers.IO) {
        runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", DEFAULT_GUI_PORT), 500) } }.isSuccess
    }

    /** Open the app, or its download page when it isn't installed. */
    fun open() {
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse(DOWNLOAD_PAGE))
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Log.w(TAG, "Couldn't open Syncthing-Fork: ${it.message}") }
    }

    /**
     * The app's own page in Android's settings, which leads to its battery choice on every version that
     * needs it (12 and up). The system-wide battery list changed its looks and wording along the way.
     */
    fun openBatterySettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", PACKAGE, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { Log.w(TAG, "Couldn't open battery settings: ${it.message}") }
    }

    companion object {
        private const val TAG = "OwnSyncthingApp"
        const val PACKAGE = "com.github.catfriend1.syncthingfork"
        private const val DOWNLOAD_PAGE = "https://github.com/researchxxl/syncthing-android/releases/latest"
        private const val DEFAULT_GUI_PORT = 8384
    }
}

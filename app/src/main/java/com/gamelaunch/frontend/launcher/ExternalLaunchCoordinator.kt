package com.gamelaunch.frontend.launcher

import android.os.Bundle
import com.gamelaunch.frontend.ui.dualscreen.ExternalAppReturnActivity
import com.gamelaunch.frontend.ui.dualscreen.ExternalAppReturnHost
import com.gamelaunch.frontend.ui.dualscreen.ExternalAppSessionState
import com.gamelaunch.frontend.ui.dualscreen.NowPlayingGame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Owns per-screen return hosts and the artwork lifecycle for external launches. */
@Singleton
class ExternalLaunchCoordinator @Inject constructor(
    private val returnHost: ExternalAppReturnHost,
    private val displayPolicy: LaunchDisplayPolicy,
    private val externalAppSessionState: ExternalAppSessionState,
) {
    private val launchMutex = Mutex()

    suspend fun launch(
        platformId: String? = null,
        dimBottomScreen: Boolean = false,
        screen: LaunchScreen? = null,
        nowPlaying: NowPlayingGame? = null,
        start: suspend (Bundle?) -> Result<Unit>,
    ): Result<Unit> = launchMutex.withLock {
        var returnActivity: ExternalAppReturnActivity? = null
        var launched = false
        try {
            val requested = displayPolicy.options(platformId, screen)
            // Set before the return host covers the menu: MainActivity.onStop reads it.
            if (requested != null && screen == LaunchScreen.BOTTOM) {
                externalAppSessionState.keepArtworkOnTop = true
                externalAppSessionState.setNowPlayingOnBottom(nowPlaying)
            }
            if (requested != null) {
                returnActivity = try {
                    returnHost.prepare(requested, returnToMenu = screen == LaunchScreen.BOTTOM)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (unavailable: Exception) {
                    // Without a return host nothing would restore the artwork or menu afterwards,
                    // so fall back to Android's normal routing rather than dropping the launch.
                    null
                }
            }
            val options = requested?.takeIf { returnActivity != null }
            if (requested != null && options == null) {
                externalAppSessionState.keepArtworkOnTop = false
                externalAppSessionState.setNowPlayingOnBottom(null)
            }
            val onTop = options != null && screen != LaunchScreen.BOTTOM
            val result = start(options)
            launched = result.isSuccess
            if (launched && onTop) externalAppSessionState.begin(dimBottomScreen, nowPlaying)
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            if (!launched) {
                externalAppSessionState.keepArtworkOnTop = false
                externalAppSessionState.setNowPlayingOnBottom(null)
                returnActivity?.finishAndRemoveTask()
            }
        }
    }
}

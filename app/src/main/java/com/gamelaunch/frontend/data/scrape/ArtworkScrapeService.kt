package com.gamelaunch.frontend.data.scrape

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Tells Android that artwork is being downloaded, so eOr isn't closed while the user is in a game,
 * and shows the progress with a Stop button. The work itself is in [ArtworkScrapeManager].
 */
@AndroidEntryPoint
class ArtworkScrapeService : Service() {

    @Inject lateinit var manager: ArtworkScrapeManager

    private val scope: CoroutineScope = MainScope()
    private var updates: Job? = null
    private var lastStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        // Android expects this after every start, also when there is nothing left to do.
        runCatching {
            ServiceCompat.startForeground(
                this, ArtworkScrapeNotifications.PROGRESS_ID,
                ArtworkScrapeNotifications.progress(this, manager.current.value),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
        }.onFailure { Log.w(TAG, "Scraping without a foreground service", it) }
        if (intent?.action == ACTION_STOP) manager.stopAll()
        updates?.cancel()
        updates = scope.launch { showProgress() }
        // If Android closes eOr, the scrape goes on when eOr is next opened.
        return START_NOT_STICKY
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun showProgress() {
        val notifications = getSystemService(NotificationManager::class.java)
        manager.current
            .flatMapLatest { scrape -> scrape?.state?.map { scrape } ?: flowOf(null) }
            .conflate()
            .collect { scrape ->
                if (scrape == null) {
                    // False when another scrape was started in the meantime, which needs the service.
                    if (stopSelfResult(lastStartId)) return@collect
                } else {
                    notifications.notify(ArtworkScrapeNotifications.PROGRESS_ID, ArtworkScrapeNotifications.progress(this, scrape))
                }
                delay(UPDATE_INTERVAL_MS)
            }
    }

    override fun onDestroy() {
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.gamelaunch.frontend.STOP_ARTWORK"
        private const val TAG = "ArtworkScrape"
        private const val UPDATE_INTERVAL_MS = 1000L

        fun start(context: Context) {
            // Refused when eOr isn't on screen. The scrape then runs without the service's protection.
            runCatching { ContextCompat.startForegroundService(context, Intent(context, ArtworkScrapeService::class.java)) }
                .onFailure { Log.w(TAG, "Scraping without a foreground service", it) }
        }
    }
}

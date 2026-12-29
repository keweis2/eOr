package com.gamelaunch.frontend.data.sync

import androidx.core.content.ContextCompat
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.gamelaunch.frontend.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.concurrent.thread

/**
 * Foreground service that runs the embedded Syncthing daemon for Save Sync. Keeps the daemon alive
 * while eOr is backgrounded (required for syncing) behind a persistent notification. While saves wait
 * for Wi-Fi or a charger it stays without the daemon, and starts it again when they're back.
 */
@AndroidEntryPoint
class SyncthingService : Service() {

    @Inject lateinit var controller: SyncthingController
    @Inject lateinit var engineManager: SyncEngineManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Handled one at a time, off the main thread. Only the newest matters.
    private val commands = Channel<Command>(Channel.CONFLATED)
    private var inForeground = false

    private class Command(val run: Boolean, val syncSaves: Boolean)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch { for (c in commands) if (c.run) startDaemon(c.syncSaves) else stopDaemon() }
        scope.launch {
            // Latest: losing Wi-Fi mustn't wait for an engine that is still starting.
            engineManager.plans.collectLatest {
                runCatching { engineManager.refresh() }.onFailure {
                    if (it is CancellationException) throw it
                    Log.e(TAG, "Couldn't apply the sync settings", it)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showNotification(intent?.getStringExtra(EXTRA_WAITING_FOR) ?: "Syncing your emulator saves")
        live = true
        // A null intent is Android restarting us: onCreate works out what should run now.
        intent ?: return START_STICKY
        commands.trySend(
            Command(intent.getBooleanExtra(EXTRA_RUN_ENGINE, false), intent.getBooleanExtra(EXTRA_SYNC_SAVES, false))
        )
        return START_STICKY
    }

    private suspend fun startDaemon(syncSaves: Boolean) {
        if (!controller.isSupported()) return
        val old = process
        if (old != null && !old.hasExited() && !stopping) return
        // A daemon that is still closing holds its database, and a new one would give up.
        old?.awaitExit()
        runCatching {
            controller.prepareConfig(pauseSaveFolders = !syncSaves)
            stopping = false
            val proc = controller.buildProcess()
            process = proc
            if (!scope.isActive) return stopDaemon() // the service was stopped meanwhile
            // Drain the daemon's merged stdout/stderr into logcat so failures are diagnosable.
            thread(name = "syncthing-log", isDaemon = true) {
                runCatching {
                    proc.inputStream.bufferedReader().forEachLine { Log.d(TAG, it) }
                }
            }
        }.onFailure { Log.e(TAG, "Failed to start Syncthing", it) }
    }

    private fun stopDaemon() {
        stopping = true
        runCatching { process?.destroy() }
    }

    override fun onDestroy() {
        live = false
        scope.cancel()
        stopDaemon()
        super.onDestroy()
    }

    private fun showNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Save Sync", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_donkey_silhouette)
            .setContentTitle("Save Sync")
            .setContentText(text)
            .setOngoing(true)
            .build()
        // Asking for the foreground again could be refused while eOr is in the background.
        if (inForeground) return nm.notify(NOTIF_ID, notification)
        inForeground = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        private const val TAG = "SyncthingService"
        private const val CHANNEL_ID = "save_sync"
        private const val NOTIF_ID = 2001
        private const val EXTRA_RUN_ENGINE = "run_engine"
        private const val EXTRA_SYNC_SAVES = "sync_saves"
        private const val EXTRA_WAITING_FOR = "waiting_for"

        /** Whether the service is up, so later commands don't count as starting it again. */
        @Volatile private var live = false

        // One daemon per app process, outliving a service instance while it closes.
        @Volatile private var process: Process? = null
        @Volatile private var stopping = false

        // Process.isAlive and the timed waitFor need Android 8.
        private fun Process.hasExited() = runCatching { exitValue() }.isSuccess

        private suspend fun Process.awaitExit() {
            withTimeoutOrNull(10_000) { while (!hasExited()) delay(100) }
        }

        fun start(context: Context, plan: SyncEngineManager.Plan) {
            val intent = Intent(context, SyncthingService::class.java)
                .putExtra(EXTRA_RUN_ENGINE, plan.runEngine)
                .putExtra(EXTRA_SYNC_SAVES, plan.syncSaves)
                .putExtra(EXTRA_WAITING_FOR, plan.waitingFor)
            // Android 12+ refuses startForegroundService from the background, even for a running one.
            if (live) context.startService(intent) else ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SyncthingService::class.java))
        }
    }
}

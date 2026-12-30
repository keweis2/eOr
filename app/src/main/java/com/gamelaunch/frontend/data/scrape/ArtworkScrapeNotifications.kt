package com.gamelaunch.frontend.data.scrape

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions

/** The quiet notification while artwork is on its way, and the one that says how it went. */
internal object ArtworkScrapeNotifications {
    const val PROGRESS_ID = 2003
    private const val RESULT_ID = 2004
    private const val PROGRESS_CHANNEL = "artwork_progress"
    private const val RESULT_CHANNEL = "artwork_result"

    fun progress(context: Context, scrape: ArtworkScrape?): Notification {
        channel(context, PROGRESS_CHANNEL, "Artwork progress", NotificationManagerCompat.IMPORTANCE_LOW)
        val state = scrape?.state?.value
        val batch = state?.batch
        val stop = PendingIntent.getService(
            context, 0,
            Intent(context, ArtworkScrapeService::class.java).setAction(ArtworkScrapeService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, PROGRESS_CHANNEL)
            .setSmallIcon(R.drawable.ic_donkey_silhouette)
            .setContentTitle(scrape?.request?.platformId?.let { "Getting artwork for ${systemName(it)}" } ?: "Getting artwork")
            .setContentText(
                when {
                    state?.phase == ScrapePhase.OFFLINE -> "Waiting for the internet"
                    batch == null -> "Checking your games"
                    else -> "${batch.completed} of ${batch.total}" +
                        if (batch.currentGameTitle.isEmpty()) "" else " · ${batch.currentGameTitle}"
                }
            )
            .setProgress(batch?.total ?: 0, batch?.completed ?: 0, batch == null)
            .setContentIntent(openEor(context))
            .addAction(0, "Stop", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
    }

    fun postResult(context: Context, scrape: ArtworkScrape) {
        val (title, text) = resultText(scrape.state.value) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        channel(context, RESULT_CHANNEL, "Artwork finished", NotificationManagerCompat.IMPORTANCE_DEFAULT)
        val notification = NotificationCompat.Builder(context, RESULT_CHANNEL)
            .setSmallIcon(R.drawable.ic_donkey_silhouette)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openEor(context))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(RESULT_ID, notification) }
    }

    /** Title and text for a scrape that's over, or null when the user stopped it. */
    fun resultText(state: ArtworkScrapeState): Pair<String, String>? {
        val found = state.batch?.succeeded ?: 0
        val games = "$found game${if (found == 1) "" else "s"}"
        return when {
            state.phase == ScrapePhase.FAILED -> "Artwork stopped" to "Something went wrong. Start it again to get the rest."
            state.phase != ScrapePhase.DONE -> null
            state.batch?.storageFull == true -> "Storage full" to "Artwork stopped after $games. Free up some space and start it again."
            found == 0 -> "Artwork is finished" to "Nothing new was found this time."
            else -> "Artwork is ready" to "Found something for $games."
        }
    }

    private fun systemName(platformId: String) = PlatformDefinitions.byId[platformId]?.displayName ?: platformId

    private fun openEor(context: Context): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }

    private fun channel(context: Context, id: String, name: String, importance: Int) =
        NotificationManagerCompat.from(context)
            .createNotificationChannel(NotificationChannelCompat.Builder(id, importance).setName(name).build())
}

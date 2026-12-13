package com.droid.ringcut.feature.editor.repository

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.droid.ringcut.R
import com.droid.ringcut.feature.editor.models.SaveOutcome

private const val CHANNEL = "saving"
private const val ID = 1
// Android drops a progress notification left behind by a killed process.
private const val STALE_MS = 60_000L
// Android drops updates that come too fast, the final one included.
private const val MIN_GAP_MS = 500L

/** Shows how a save is going in the notification shade. */
interface ExportNotifier {
    fun progress(percent: Int)
    fun done(fileName: String, outcome: SaveOutcome)
    fun failed()
    fun clear()
}

class SystemExportNotifier(private val context: Context) : ExportNotifier {
    private val manager = NotificationManagerCompat.from(context)

    private var lastPercent = 0
    private var lastAt = 0L

    override fun progress(percent: Int) {
        val now = SystemClock.elapsedRealtime()
        if (percent != 0 && (percent == lastPercent || now - lastAt < MIN_GAP_MS)) return
        lastPercent = percent
        lastAt = now
        show(
            builder(context.getString(R.string.saving_ringtone))
                .setContentText(context.getString(R.string.percent, percent))
                .setProgress(100, percent, false)
                .setOngoing(true)
                .setTimeoutAfter(STALE_MS),
        )
    }

    override fun done(fileName: String, outcome: SaveOutcome) {
        val title = when (outcome) {
            SaveOutcome.RingtoneSet -> R.string.ringtone_set
            SaveOutcome.NotSet -> R.string.not_set
            SaveOutcome.Saved -> R.string.ringtone_saved
        }
        show(builder(context.getString(title)).setContentText(fileName).setAutoCancel(true))
    }

    override fun failed() = show(builder(context.getString(R.string.save_failed_title)).setAutoCancel(true))

    override fun clear() = manager.cancel(ID)

    private fun builder(title: String) = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setOnlyAlertOnce(true)
        .setContentIntent(openApp())

    private fun openApp(): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(launch.component)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    // Without the permission Android drops the notification; saving goes on.
    @SuppressLint("MissingPermission")
    private fun show(builder: NotificationCompat.Builder) {
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.channel_saving))
                .build(),
        )
        manager.notify(ID, builder.build())
    }
}

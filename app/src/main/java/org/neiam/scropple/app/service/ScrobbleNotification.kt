package org.neiam.scropple.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.neiam.scropple.app.MainActivity
import org.neiam.scropple.app.R

/**
 * Optional persistent indicator that Scropple is watching playback. Uses an
 * IMPORTANCE_MIN channel — the most minimal presentation Android offers:
 * collapsed, silent, no status-bar icon, minimized at the bottom of the shade.
 */
class ScrobbleNotification(private val context: Context) {

    private val nm = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Scrobbling status",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Persistent indicator that Scropple is active."
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        nm.createNotificationChannel(channel)
    }

    fun show(title: String, text: String?) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_scropple)
            .setContentTitle(title)
            .apply { if (!text.isNullOrBlank()) setContentText(text) }
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(pi)
            .build()
        nm.notify(NOTIF_ID, notification)
    }

    fun cancel() = nm.cancel(NOTIF_ID)

    private companion object {
        const val CHANNEL_ID = "scropple_status"
        const val NOTIF_ID = 1
    }
}

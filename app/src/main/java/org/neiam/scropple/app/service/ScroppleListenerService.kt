package org.neiam.scropple.app.service

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.neiam.scropple.app.ScroppleApp

/**
 * The notification-listener grant is purely the key that unlocks
 * MediaSessionManager — we don't actually read notification *content*. When the
 * service connects, we spin up the [MediaSessionWatcher]; when it disconnects
 * (permission revoked / system teardown), we tear it down.
 */
class ScroppleListenerService : NotificationListenerService() {

    private var watcher: MediaSessionWatcher? = null

    override fun onListenerConnected() {
        val container = (application as ScroppleApp).container
        watcher = MediaSessionWatcher(this, container).also {
            it.start(ComponentName(this, ScroppleListenerService::class.java))
        }
    }

    override fun onListenerDisconnected() {
        watcher?.stop()
        watcher = null
    }

    // We intentionally ignore notification post/remove; media comes via MediaSessionManager.
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit
}

package org.neiam.scropple.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.neiam.scropple.app.service.ScroppleListenerService

/** True if the user has granted notification access to our listener service. */
fun isNotificationAccessGranted(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    val ours = ComponentName(context, ScroppleListenerService::class.java)
    return enabled.split(":").any { ComponentName.unflattenFromString(it) == ours }
}

/** Opens the system "Notification access" screen so the user can grant it. */
fun openNotificationAccessSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

package org.neiam.scropple.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.neiam.scropple.app.engine.AppFilter

/**
 * Non-secret app preferences (the per-app scrobble filter). Backed by plain
 * SharedPreferences; exposes a [StateFlow] of the derived [AppFilter].
 */
class AppPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("scropple_prefs", Context.MODE_PRIVATE)

    private val _filter = MutableStateFlow(buildFilter())
    val filter: StateFlow<AppFilter> = _filter

    var allowlistMode: Boolean
        get() = prefs.getBoolean(KEY_ALLOWLIST_MODE, false)
        set(v) { prefs.edit().putBoolean(KEY_ALLOWLIST_MODE, v).apply(); refresh() }

    var allowed: Set<String>
        get() = prefs.getStringSet(KEY_ALLOWED, emptySet()).orEmpty()
        set(v) { prefs.edit().putStringSet(KEY_ALLOWED, v).apply(); refresh() }

    var extraDenied: Set<String>
        get() = prefs.getStringSet(KEY_EXTRA_DENIED, emptySet()).orEmpty()
        set(v) { prefs.edit().putStringSet(KEY_EXTRA_DENIED, v).apply(); refresh() }

    /** Opt-in persistent (IMPORTANCE_MIN) status notification. */
    private val _persistentNotification =
        MutableStateFlow(prefs.getBoolean(KEY_PERSISTENT_NOTIF, false))
    val persistentNotification: StateFlow<Boolean> = _persistentNotification

    fun setPersistentNotification(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PERSISTENT_NOTIF, enabled).apply()
        _persistentNotification.value = enabled
    }

    private fun refresh() { _filter.value = buildFilter() }

    private fun buildFilter(): AppFilter =
        AppFilter(
            denied = AppFilter.DEFAULT_DENY + extraDenied,
            allowed = if (allowlistMode) allowed else null,
        )

    private companion object {
        const val KEY_ALLOWLIST_MODE = "allowlist_mode"
        const val KEY_ALLOWED = "allowed"
        const val KEY_EXTRA_DENIED = "extra_denied"
        const val KEY_PERSISTENT_NOTIF = "persistent_notification"
    }
}

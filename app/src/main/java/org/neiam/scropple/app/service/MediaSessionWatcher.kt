package org.neiam.scropple.app.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.neiam.scropple.app.AppContainer
import org.neiam.scropple.app.engine.ScrobbleEngine
import org.neiam.scropple.app.engine.Track

/**
 * Watches every active [MediaController] exposed via [MediaSessionManager] and
 * feeds metadata/playback events into the [ScrobbleEngine]. Requires the
 * notification-listener grant (the [component] passed to [start]).
 */
class MediaSessionWatcher(
    context: Context,
    private val container: AppContainer,
) {
    private val msm =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val controllers = HashMap<String, ControllerHandle>()
    private var tickerJob: Job? = null

    private val notification = ScrobbleNotification(context)
    @Volatile private var notifEnabled = false
    private var lastNowPlaying: Track? = null

    private val engine = ScrobbleEngine(
        appFilter = container.prefsStore.filter.value,
        clock = { SystemClock.elapsedRealtime() },
        epochSec = { System.currentTimeMillis() / 1000 },
        onNowPlaying = { track ->
            container.setNowPlaying(track)
            lastNowPlaying = track
            if (notifEnabled) notification.show(NOTIF_TITLE, "${track.artist} – ${track.title}")
            scope.launch { container.dispatcher.nowPlaying(track) }
        },
        onScrobble = { track, ts ->
            Log.i(TAG, "scrobble: ${track.artist} - ${track.title} @${ts}")
            scope.launch { container.dispatcher.enqueueScrobble(track, ts, System.currentTimeMillis()) }
        },
    )

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list ->
            syncControllers(list ?: emptyList())
        }

    fun start(component: ComponentName) {
        notification.ensureChannel()
        msm.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
        runCatching { msm.getActiveSessions(component) }
            .onSuccess { syncControllers(it) }
            .onFailure { Log.w(TAG, "getActiveSessions failed", it) }

        scope.launch { container.prefsStore.filter.collect { engine.appFilter = it } }
        scope.launch {
            container.prefsStore.persistentNotification.collect { enabled ->
                notifEnabled = enabled
                if (enabled) {
                    val np = lastNowPlaying
                    if (np != null) notification.show(NOTIF_TITLE, "${np.artist} – ${np.title}")
                    else notification.show(NOTIF_IDLE, null)
                } else {
                    notification.cancel()
                }
            }
        }
        tickerJob = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                engine.tick()
            }
        }
        Log.i(TAG, "watcher started")
    }

    fun stop() {
        msm.removeOnActiveSessionsChangedListener(sessionsListener)
        controllers.values.forEach { it.unregister() }
        controllers.clear()
        tickerJob?.cancel()
        scope.cancel()
        container.setNowPlaying(null)
        notification.cancel()
        Log.i(TAG, "watcher stopped")
    }

    private fun syncControllers(list: List<MediaController>) {
        val active = list.associateBy { it.packageName }

        (controllers.keys - active.keys).toList().forEach { pkg ->
            controllers.remove(pkg)?.unregister()
            engine.removeSession(pkg)
        }

        for ((pkg, controller) in active) {
            if (controllers.containsKey(pkg)) continue
            val handle = ControllerHandle(pkg, controller).also { it.register() }
            controllers[pkg] = handle
            controller.metadata?.toTrack(pkg)?.let { engine.updateMetadata(pkg, it) }
            engine.updateState(pkg, controller.playbackState.isPlaying())
        }

        if (controllers.isEmpty()) {
            lastNowPlaying = null
            container.setNowPlaying(null)
            if (notifEnabled) notification.show(NOTIF_IDLE, null)
        }
    }

    private inner class ControllerHandle(val pkg: String, val controller: MediaController) {
        private val cb = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                metadata?.toTrack(pkg)?.let { engine.updateMetadata(pkg, it) }
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                engine.updateState(pkg, state.isPlaying())
            }

            override fun onSessionDestroyed() {
                engine.removeSession(pkg)
                controllers.remove(pkg)
            }
        }

        fun register() = controller.registerCallback(cb, handler)
        fun unregister() = controller.unregisterCallback(cb)
    }

    private companion object {
        const val TAG = "ScroppleWatcher"
        const val TICK_MS = 15_000L
        const val NOTIF_TITLE = "Scrobbling"
        const val NOTIF_IDLE = "Scropple is watching for playback"
    }
}

private fun PlaybackState?.isPlaying(): Boolean =
    this?.state == PlaybackState.STATE_PLAYING

/** Map a player's [MediaMetadata] into our [Track], or null if not scrobbleable. */
private fun MediaMetadata.toTrack(pkg: String): Track? {
    val title = getString(MediaMetadata.METADATA_KEY_TITLE)?.trim()
    val artist = (getString(MediaMetadata.METADATA_KEY_ARTIST)
        ?: getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))?.trim()
    if (title.isNullOrBlank() || artist.isNullOrBlank()) return null
    return Track(
        artist = artist,
        title = title,
        album = getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim()?.ifBlank { null },
        albumArtist = getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim()?.ifBlank { null },
        durationMs = getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
        sourcePackage = pkg,
    )
}

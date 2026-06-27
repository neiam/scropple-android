package org.neiam.scropple.app.engine

/**
 * Orchestrates one [ScrobbleSession] per active player package and applies the
 * [AppFilter]. The watcher feeds it metadata/state events; it emits now-playing
 * and scrobble callbacks.
 */
class ScrobbleEngine(
    @Volatile var appFilter: AppFilter,
    private val clock: () -> Long,      // monotonic milliseconds (e.g. elapsedRealtime)
    private val epochSec: () -> Long,   // wall-clock epoch seconds
    private val onNowPlaying: (Track) -> Unit,
    private val onScrobble: (Track, Long) -> Unit,
) {
    private val sessions = HashMap<String, ScrobbleSession>()

    @Synchronized
    fun updateMetadata(pkg: String, track: Track) {
        if (!appFilter.allows(pkg) || !track.isScrobbleable) return
        session(pkg).onTrack(track, clock(), epochSec())
    }

    @Synchronized
    fun updateState(pkg: String, isPlaying: Boolean) {
        if (!appFilter.allows(pkg)) return
        sessions[pkg]?.onState(isPlaying, clock(), epochSec())
    }

    @Synchronized
    fun removeSession(pkg: String) {
        sessions.remove(pkg)
    }

    @Synchronized
    fun tick() {
        val t = clock()
        sessions.values.forEach { it.tick(t) }
    }

    private fun session(pkg: String) =
        sessions.getOrPut(pkg) { ScrobbleSession(onNowPlaying, onScrobble) }
}

package org.neiam.scropple.app.engine

/**
 * Per-player scrobble timing state machine. Pure logic — all time is passed in,
 * so it is fully unit-testable without Android.
 *
 * Scrobble rule (Last.fm canonical): the track must be longer than 30s and must
 * have been *played* for at least half its length, or 4 minutes, whichever is
 * lower. "Played" means wall-clock time spent in the PLAYING state, so pauses
 * and seeks do not inflate it.
 */
class ScrobbleSession(
    private val onNowPlaying: (Track) -> Unit,
    /** Called once per track when it qualifies; second arg is start epoch seconds. */
    private val onScrobble: (Track, Long) -> Unit,
) {
    private var track: Track? = null
    private var playedMs = 0L
    private var playing = false
    private var lastTickMs = 0L
    private var startedEpochSec = 0L
    private var nowPlayingSent = false
    private var scrobbled = false

    /** New or refreshed metadata for this session. */
    fun onTrack(newTrack: Track, monotonicMs: Long, epochSec: Long) {
        if (track?.key() == newTrack.key()) {
            track = newTrack // same track, just refreshed fields (e.g. late duration)
            return
        }
        track = newTrack
        playedMs = 0L
        lastTickMs = monotonicMs
        startedEpochSec = if (playing) epochSec else 0L
        nowPlayingSent = false
        scrobbled = false
        if (playing && newTrack.isScrobbleable) emitNowPlaying(newTrack)
    }

    /** Playback state changed (play/pause/stop). */
    fun onState(isPlaying: Boolean, monotonicMs: Long, epochSec: Long) {
        accumulate(monotonicMs)
        playing = isPlaying
        lastTickMs = monotonicMs
        val t = track ?: return
        if (isPlaying) {
            if (startedEpochSec == 0L) startedEpochSec = epochSec
            if (!nowPlayingSent && t.isScrobbleable) emitNowPlaying(t)
        }
        maybeScrobble(t)
    }

    /** Periodic tick so the threshold is reached during uninterrupted playback. */
    fun tick(monotonicMs: Long) {
        accumulate(monotonicMs)
        lastTickMs = monotonicMs
        track?.let { maybeScrobble(it) }
    }

    private fun accumulate(monotonicMs: Long) {
        if (playing && monotonicMs > lastTickMs) playedMs += monotonicMs - lastTickMs
    }

    private fun emitNowPlaying(t: Track) {
        onNowPlaying(t)
        nowPlayingSent = true
    }

    private fun maybeScrobble(t: Track) {
        if (scrobbled || !t.isScrobbleable) return
        val dur = t.durationMs
        if (dur in 1..MIN_TRACK_MS) return // too short to count
        val threshold = if (dur <= 0) MAX_THRESHOLD_MS else minOf(dur / 2, MAX_THRESHOLD_MS)
        if (playedMs >= threshold) {
            scrobbled = true
            onScrobble(t, startedEpochSec)
        }
    }

    companion object {
        const val MIN_TRACK_MS = 30_000L
        const val MAX_THRESHOLD_MS = 240_000L
    }
}

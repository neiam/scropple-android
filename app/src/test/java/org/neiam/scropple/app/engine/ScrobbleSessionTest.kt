package org.neiam.scropple.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrobbleSessionTest {

    private fun track(durationMs: Long) =
        Track("Boards of Canada", "Roygbiv", "MHTRTC", null, durationMs, "com.example.player")

    private class Recorder {
        var nowPlaying: Track? = null
        var scrobbled: Track? = null
        var scrobbleTs: Long = -1
        var scrobbleCount = 0
        val session = ScrobbleSession(
            onNowPlaying = { nowPlaying = it },
            onScrobble = { t, ts -> scrobbled = t; scrobbleTs = ts; scrobbleCount++ },
        )
    }

    @Test
    fun `now playing is emitted when playback starts`() {
        val r = Recorder()
        r.session.onTrack(track(200_000), monotonicMs = 0, epochSec = 1_000)
        assertNull(r.nowPlaying) // metadata arrived but not yet playing
        r.session.onState(isPlaying = true, monotonicMs = 0, epochSec = 1_000)
        assertEquals("Roygbiv", r.nowPlaying?.title)
    }

    @Test
    fun `scrobbles after half the duration of actual playback`() {
        val r = Recorder()
        r.session.onTrack(track(200_000), 0, 1_000)          // 200s track -> threshold 100s
        r.session.onState(isPlaying = true, 0, 1_000)
        r.session.tick(50_000)
        assertEquals(0, r.scrobbleCount)                     // only 50s played
        r.session.tick(100_001)
        assertEquals(1, r.scrobbleCount)                     // crossed 100s
        assertEquals(1_000, r.scrobbleTs)                    // timestamp = start epoch
    }

    @Test
    fun `paused time does not count toward the threshold`() {
        val r = Recorder()
        r.session.onTrack(track(200_000), 0, 1_000)
        r.session.onState(isPlaying = true, 0, 1_000)
        r.session.onState(isPlaying = false, 60_000, 1_060)  // played 60s, then pause
        r.session.tick(1_000_000)                            // huge wall gap while paused
        assertEquals(0, r.scrobbleCount)                     // still only 60s of real playback
        r.session.onState(isPlaying = true, 1_000_000, 2_000)
        r.session.tick(1_041_000)                            // +41s = 101s total
        assertEquals(1, r.scrobbleCount)
    }

    @Test
    fun `tracks under 30 seconds never scrobble`() {
        val r = Recorder()
        r.session.onTrack(track(20_000), 0, 1_000)
        r.session.onState(isPlaying = true, 0, 1_000)
        r.session.tick(60_000)
        assertEquals(0, r.scrobbleCount)
    }

    @Test
    fun `scrobble fires only once per track`() {
        val r = Recorder()
        r.session.onTrack(track(200_000), 0, 1_000)
        r.session.onState(isPlaying = true, 0, 1_000)
        r.session.tick(150_000)
        r.session.tick(180_000)
        assertEquals(1, r.scrobbleCount)
    }

    @Test
    fun `unknown duration scrobbles after four minutes`() {
        val r = Recorder()
        r.session.onTrack(track(0), 0, 1_000)                // duration unknown
        r.session.onState(isPlaying = true, 0, 1_000)
        r.session.tick(239_000)
        assertEquals(0, r.scrobbleCount)
        r.session.tick(240_001)
        assertTrue(r.scrobbleCount == 1)
    }
}

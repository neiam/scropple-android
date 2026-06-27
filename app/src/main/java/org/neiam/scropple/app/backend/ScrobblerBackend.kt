package org.neiam.scropple.app.backend

/** Provider-agnostic scrobble payload. */
data class ScrobbleData(
    val artist: String,
    val track: String,
    val album: String?,
    val albumArtist: String?,
    val durationSec: Int?,
    /** Epoch seconds when playback started. */
    val timestampSec: Long,
)

/** A scrobble destination (Last.fm, ListenBrainz, an HTTP endpoint, …). */
interface ScrobblerBackend {
    val id: String
    val displayName: String

    /** Best-effort "now playing" ping; failures are ignored by callers. */
    suspend fun updateNowPlaying(s: ScrobbleData): Result<Unit>

    /** Submit a batch of completed scrobbles. Implementations honor their own batch caps. */
    suspend fun scrobble(batch: List<ScrobbleData>): Result<Unit>
}

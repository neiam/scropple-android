package org.neiam.scropple.app.engine

/** A normalized media track, independent of the player it came from. */
data class Track(
    val artist: String,
    val title: String,
    val album: String?,
    val albumArtist: String?,
    /** Duration in milliseconds; 0 when the player did not report it. */
    val durationMs: Long,
    /** Source app package, used for per-app filtering. */
    val sourcePackage: String,
) {
    val isScrobbleable: Boolean
        get() = artist.isNotBlank() && title.isNotBlank()

    /** Stable identity used to detect track changes (album included so live/studio differ). */
    fun key(): String = "$artist$title${album.orEmpty()}"
}

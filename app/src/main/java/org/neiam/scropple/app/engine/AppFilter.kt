package org.neiam.scropple.app.engine

/**
 * Decides whether a media session from a given package should be scrobbled.
 *
 * There is no OS flag distinguishing audio from video sessions, so we filter by
 * package. [denied] always wins; if [allowed] is non-null we operate in
 * allow-list mode (unknown apps are ignored until the user enables them).
 */
class AppFilter(
    private val denied: Set<String> = DEFAULT_DENY,
    private val allowed: Set<String>? = null,
) {
    fun allows(pkg: String): Boolean {
        if (pkg in denied) return false
        return allowed?.contains(pkg) ?: true
    }

    companion object {
        /** Known video / non-music apps we never scrobble by default. */
        val DEFAULT_DENY: Set<String> = setOf(
            "com.google.android.youtube",
            "com.netflix.mediaclient",
            "com.amazon.avod.thirdpartyclient",
            "com.disney.disneyplus",
            "com.hulu.plus",
            "com.zhiliaoapp.musically",   // TikTok
            "tv.twitch.android.app",
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.google.android.apps.youtube.kids",
            "com.plexapp.android",
            "org.videolan.vlc",            // VLC
            "com.mxtech.videoplayer.ad",   // MX Player (Free)
            "com.mxtech.videoplayer.pro",  // MX Player (Pro)
            "org.kde.kdeconnect_tp",       // KDE Connect (relays desktop media)
        )
    }
}

package org.neiam.scropple.app.data

import kotlinx.serialization.Serializable

enum class BackendType { LASTFM, LISTENBRAINZ, HTTP }

/** Persisted configuration for a single scrobble destination. */
@Serializable
data class BackendConfig(
    val id: String,
    val type: BackendType,
    val label: String,
    val enabled: Boolean = true,
    // Last.fm
    val lastfmSessionKey: String? = null,
    val lastfmUsername: String? = null,
    // ListenBrainz
    val listenBrainzToken: String? = null,
    // Generic HTTP / scropple-server
    val httpBaseUrl: String? = null,
    val httpToken: String? = null,
)

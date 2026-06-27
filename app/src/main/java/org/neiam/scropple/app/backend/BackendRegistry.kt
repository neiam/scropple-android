package org.neiam.scropple.app.backend

import okhttp3.OkHttpClient
import org.neiam.scropple.app.data.BackendConfig
import org.neiam.scropple.app.data.BackendConfigStore
import org.neiam.scropple.app.data.BackendType

/** Builds live [ScrobblerBackend] instances from the persisted configs. */
class BackendRegistry(
    private val store: BackendConfigStore,
    private val client: OkHttpClient,
) {
    /** All currently-enabled, sufficiently-configured backends. */
    fun enabled(): List<ScrobblerBackend> =
        store.configs.value.filter { it.enabled }.mapNotNull(::build)

    fun byId(id: String): ScrobblerBackend? =
        store.configs.value.firstOrNull { it.id == id }?.let(::build)

    private fun build(c: BackendConfig): ScrobblerBackend? = when (c.type) {
        BackendType.LASTFM -> c.lastfmSessionKey?.let {
            LastfmBackend(c.id, c.label, it, client)
        }
        BackendType.LISTENBRAINZ -> c.listenBrainzToken?.let {
            ListenBrainzBackend(c.id, c.label, it, client)
        }
        BackendType.HTTP -> {
            val url = c.httpBaseUrl
            val token = c.httpToken
            if (url.isNullOrBlank() || token.isNullOrBlank()) null
            else HttpBackend(c.id, c.label, url, token, client)
        }
    }
}

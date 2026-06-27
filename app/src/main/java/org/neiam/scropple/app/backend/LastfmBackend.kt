package org.neiam.scropple.app.backend

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

/**
 * Last.fm scrobbling — https://www.last.fm/api/scrobbling
 *
 * All authenticated calls are signed: sort params by name, concatenate
 * name+value, append the shared secret, MD5-hex. `format` is excluded from the
 * signature. A session key (`sk`) is obtained once via [authenticate].
 *
 * NOTE: set [API_KEY]/[API_SECRET] to your registered app credentials.
 */
class LastfmBackend(
    override val id: String,
    override val displayName: String,
    private val sessionKey: String,
    private val client: OkHttpClient,
    private val root: String = "https://ws.audioscrobbler.com/2.0/",
) : ScrobblerBackend {

    override suspend fun updateNowPlaying(s: ScrobbleData): Result<Unit> {
        val params = sortedMapOf(
            "method" to "track.updateNowPlaying",
            "artist" to s.artist,
            "track" to s.track,
            "api_key" to API_KEY,
            "sk" to sessionKey,
        )
        s.album?.let { params["album"] = it }
        s.albumArtist?.let { params["albumArtist"] = it }
        s.durationSec?.let { params["duration"] = it.toString() }
        return call(params)
    }

    override suspend fun scrobble(batch: List<ScrobbleData>): Result<Unit> {
        if (batch.isEmpty()) return Result.success(Unit)
        // Last.fm accepts up to 50 scrobbles per call.
        for (chunk in batch.chunked(50)) {
            val params = sortedMapOf(
                "method" to "track.scrobble",
                "api_key" to API_KEY,
                "sk" to sessionKey,
            )
            chunk.forEachIndexed { i, s ->
                params["artist[$i]"] = s.artist
                params["track[$i]"] = s.track
                params["timestamp[$i]"] = s.timestampSec.toString()
                s.album?.let { params["album[$i]"] = it }
                s.albumArtist?.let { params["albumArtist[$i]"] = it }
                s.durationSec?.let { params["duration[$i]"] = it.toString() }
            }
            val res = call(params)
            if (res.isFailure) return res
        }
        return Result.success(Unit)
    }

    private suspend fun call(params: MutableMap<String, String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val signed = sign(params)
                val form = FormBody.Builder().apply {
                    signed.forEach { (k, v) -> add(k, v) }
                    add("format", "json")
                }.build()
                val req = Request.Builder().url(root).post(form).build()
                client.newCall(req).execute().use { resp ->
                    require(resp.isSuccessful) { "Last.fm HTTP ${resp.code}" }
                }
            }
        }

    companion object {
        // TODO: register an app at https://www.last.fm/api/account/create and fill these in.
        const val API_KEY = ""
        const val API_SECRET = ""

        private fun sign(params: Map<String, String>): Map<String, String> {
            val sigBase = params.toSortedMap()
                .entries.joinToString("") { (k, v) -> "$k$v" } + API_SECRET
            return params + ("api_sig" to md5(sigBase))
        }

        private fun md5(s: String): String =
            MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }

        /**
         * Exchanges a username/password for a session key via auth.getMobileSession.
         * Returns the `sk` string on success.
         */
        suspend fun authenticate(
            username: String,
            password: String,
            client: OkHttpClient,
            root: String = "https://ws.audioscrobbler.com/2.0/",
        ): Result<String> = withContext(Dispatchers.IO) {
            runCatching {
                val params = sortedMapOf(
                    "method" to "auth.getMobileSession",
                    "username" to username,
                    "password" to password,
                    "api_key" to API_KEY,
                )
                val signed = sign(params)
                val form = FormBody.Builder().apply {
                    signed.forEach { (k, v) -> add(k, v) }
                    add("format", "json")
                }.build()
                val req = Request.Builder().url(root).post(form).build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    require(resp.isSuccessful) { "Last.fm auth HTTP ${resp.code}: $raw" }
                    // Minimal extraction to avoid pulling a model just for `sk`.
                    Regex("\"key\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
                        ?: error("no session key in response: $raw")
                }
            }
        }
    }
}

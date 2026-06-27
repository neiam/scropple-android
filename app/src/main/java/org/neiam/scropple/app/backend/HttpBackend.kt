package org.neiam.scropple.app.backend

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Generic HTTP backend that targets a scropple-server compatible endpoint
 * (`POST {baseUrl}/api/v1/scrobble` and `/now-playing`, Bearer auth). This is
 * the "custom backend" — point it at any server that speaks the same JSON.
 */
class HttpBackend(
    override val id: String,
    override val displayName: String,
    baseUrl: String,
    private val token: String,
    private val client: OkHttpClient,
    private val json: Json = Json { encodeDefaults = true },
) : ScrobblerBackend {

    private val base = baseUrl.trimEnd('/')
    private val jsonMedia = "application/json".toMediaType()

    @Serializable
    private data class Body(
        val artist: String,
        val track: String,
        val album: String? = null,
        val albumArtist: String? = null,
        val durationSec: Int? = null,
        val timestamp: Long? = null,
    )

    private fun ScrobbleData.toBody() =
        Body(artist, track, album, albumArtist, durationSec, timestampSec)

    override suspend fun updateNowPlaying(s: ScrobbleData): Result<Unit> =
        post("$base/api/v1/now-playing", json.encodeToString(s.toBody()))

    override suspend fun scrobble(batch: List<ScrobbleData>): Result<Unit> =
        post("$base/api/v1/scrobble", json.encodeToString(batch.map { it.toBody() }))

    private suspend fun post(url: String, body: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .post(body.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                require(resp.isSuccessful) { "HTTP ${resp.code} from $url" }
            }
        }
    }
}

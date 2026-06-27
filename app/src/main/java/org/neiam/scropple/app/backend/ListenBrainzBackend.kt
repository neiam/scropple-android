package org.neiam.scropple.app.backend

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * ListenBrainz backend — https://listenbrainz.readthedocs.io/en/latest/users/api/core.html
 * Auth is a single user token sent as `Authorization: Token <token>`.
 */
class ListenBrainzBackend(
    override val id: String,
    override val displayName: String,
    private val token: String,
    private val client: OkHttpClient,
    private val root: String = "https://api.listenbrainz.org",
    private val json: Json = Json { encodeDefaults = true },
) : ScrobblerBackend {

    private val jsonMedia = "application/json".toMediaType()

    private fun trackMetadata(s: ScrobbleData): JsonObject = buildJsonObject {
        put("artist_name", s.artist)
        put("track_name", s.track)
        s.album?.let { put("release_name", it) }
        if (s.durationSec != null || s.albumArtist != null) {
            put("additional_info", buildJsonObject {
                s.durationSec?.let { put("duration", it) }
                s.albumArtist?.let { put("release_artist_name", it) }
            })
        }
    }

    override suspend fun updateNowPlaying(s: ScrobbleData): Result<Unit> {
        val payload = buildJsonObject {
            put("listen_type", "playing_now")
            put("payload", buildJsonArray {
                add(buildJsonObject { put("track_metadata", trackMetadata(s)) })
            })
        }
        return post(json.encodeToString(JsonObject.serializer(), payload))
    }

    override suspend fun scrobble(batch: List<ScrobbleData>): Result<Unit> {
        if (batch.isEmpty()) return Result.success(Unit)
        val payload = buildJsonObject {
            put("listen_type", if (batch.size == 1) "single" else "import")
            put("payload", buildJsonArray {
                batch.forEach { s ->
                    add(buildJsonObject {
                        put("listened_at", s.timestampSec)
                        put("track_metadata", trackMetadata(s))
                    })
                }
            })
        }
        return post(json.encodeToString(JsonObject.serializer(), payload))
    }

    private suspend fun post(body: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$root/1/submit-listens")
                .addHeader("Authorization", "Token $token")
                .post(body.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                require(resp.isSuccessful) { "ListenBrainz HTTP ${resp.code}" }
            }
        }
    }
}

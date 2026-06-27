package org.neiam.scropple.app.backend

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.neiam.scropple.app.data.db.DispatchDao
import org.neiam.scropple.app.data.db.DispatchEntity
import org.neiam.scropple.app.engine.Track
import org.neiam.scropple.app.work.QueueDrainWorker
import java.util.concurrent.TimeUnit

/**
 * Turns engine output into durable deliveries. Scrobbles are written to the
 * Room queue first (one row per enabled backend) and then a drain worker is
 * kicked; now-playing is fire-and-forget directly to each backend.
 */
class Dispatcher(
    private val dao: DispatchDao,
    private val registry: BackendRegistry,
    private val appContext: Context,
) {
    fun toData(track: Track, timestampSec: Long) = ScrobbleData(
        artist = track.artist,
        track = track.title,
        album = track.album,
        albumArtist = track.albumArtist,
        durationSec = (track.durationMs / 1000).toInt().takeIf { it > 0 },
        timestampSec = timestampSec,
    )

    /** Persist a completed scrobble for every enabled backend, then drain. */
    suspend fun enqueueScrobble(track: Track, timestampSec: Long, now: Long) {
        val backends = registry.enabled()
        if (backends.isEmpty()) return
        val data = toData(track, timestampSec)
        dao.insertAll(backends.map { b ->
            DispatchEntity(
                backendId = b.id,
                artist = data.artist,
                track = data.track,
                album = data.album,
                albumArtist = data.albumArtist,
                durationSec = data.durationSec,
                timestampSec = data.timestampSec,
                createdAt = now,
            )
        })
        scheduleDrain()
    }

    /** Best-effort now-playing to all enabled backends. */
    suspend fun nowPlaying(track: Track) {
        val data = toData(track, 0)
        registry.enabled().forEach { it.updateNowPlaying(data) }
    }

    private fun scheduleDrain() {
        val req = OneTimeWorkRequestBuilder<QueueDrainWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(appContext)
            .enqueueUniqueWork("scropple-drain", ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }
}

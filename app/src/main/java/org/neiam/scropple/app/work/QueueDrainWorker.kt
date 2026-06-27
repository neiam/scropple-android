package org.neiam.scropple.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.neiam.scropple.app.ScroppleApp
import org.neiam.scropple.app.backend.ScrobbleData

/**
 * Drains the dispatch queue: for each backend with pending rows, submit a batch
 * and mark delivered on success. Failures bump the attempt counter and ask
 * WorkManager to retry with backoff.
 */
class QueueDrainWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as ScroppleApp).container
        val dao = container.db.dispatchDao()
        var anyFailed = false

        for (backendId in dao.pendingBackendIds()) {
            val backend = container.registry.byId(backendId) ?: continue
            val rows = dao.pendingForBackend(backendId)
            if (rows.isEmpty()) continue

            val batch = rows.map {
                ScrobbleData(it.artist, it.track, it.album, it.albumArtist, it.durationSec, it.timestampSec)
            }
            val result = backend.scrobble(batch)
            if (result.isSuccess) {
                dao.markDelivered(rows.map { it.id })
            } else {
                dao.bumpAttempts(rows.map { it.id })
                anyFailed = true
            }
        }

        // Drop delivered rows older than 30 days to bound the table.
        dao.pruneDelivered(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000)

        return if (anyFailed) Result.retry() else Result.success()
    }
}

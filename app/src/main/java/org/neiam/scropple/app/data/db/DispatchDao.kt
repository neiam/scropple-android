package org.neiam.scropple.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DispatchDao {

    @Insert
    suspend fun insertAll(rows: List<DispatchEntity>)

    @Query("SELECT DISTINCT backendId FROM dispatch WHERE delivered = 0")
    suspend fun pendingBackendIds(): List<String>

    @Query("SELECT * FROM dispatch WHERE delivered = 0 AND backendId = :backendId ORDER BY timestampSec ASC LIMIT :limit")
    suspend fun pendingForBackend(backendId: String, limit: Int = 50): List<DispatchEntity>

    @Query("UPDATE dispatch SET delivered = 1 WHERE id IN (:ids)")
    suspend fun markDelivered(ids: List<Long>)

    @Query("UPDATE dispatch SET attempts = attempts + 1 WHERE id IN (:ids)")
    suspend fun bumpAttempts(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM dispatch WHERE delivered = 0")
    suspend fun pendingCount(): Int

    /** Recent history (delivered or not) for the UI. */
    @Query("SELECT * FROM dispatch ORDER BY timestampSec DESC, id DESC LIMIT :limit")
    fun recent(limit: Int = 100): Flow<List<DispatchEntity>>

    @Query("DELETE FROM dispatch WHERE delivered = 1 AND createdAt < :olderThan")
    suspend fun pruneDelivered(olderThan: Long)
}

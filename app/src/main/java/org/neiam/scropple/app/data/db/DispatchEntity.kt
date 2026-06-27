package org.neiam.scropple.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One pending delivery of one scrobble to one backend. The offline queue: rows
 * are created when a scrobble qualifies and removed (or marked delivered) once
 * accepted by the backend. One row per (scrobble × backend) keeps per-backend
 * retry independent.
 */
@Entity(tableName = "dispatch")
data class DispatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val backendId: String,
    val artist: String,
    val track: String,
    val album: String?,
    val albumArtist: String?,
    val durationSec: Int?,
    val timestampSec: Long,
    val attempts: Int = 0,
    val delivered: Boolean = false,
    val createdAt: Long,
)

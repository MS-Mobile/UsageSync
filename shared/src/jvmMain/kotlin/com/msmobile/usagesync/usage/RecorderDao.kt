package com.msmobile.usagesync.usage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.msmobile.usagesync.apps.SeenApp

@Dao
interface RecorderDao {
    @Insert
    suspend fun insert(event: RecordedEventEntity)

    /** Moves the newest event when it is a heartbeat already. Returns how many rows changed. */
    @Query(
        "UPDATE recorded_event SET timestamp = :at " +
            "WHERE id = (SELECT MAX(id) FROM recorded_event) AND type = 'HEARTBEAT'",
    )
    suspend fun moveHeartbeat(at: Long): Int

    @Query("SELECT * FROM recorded_event WHERE timestamp >= :from AND timestamp < :until ORDER BY timestamp, id")
    suspend fun events(from: Long, until: Long): List<RecordedEventEntity>

    @Query("DELETE FROM recorded_event WHERE timestamp < :before")
    suspend fun deleteEventsBefore(before: Long)

    @Query("SELECT * FROM seen_app")
    suspend fun apps(): List<SeenApp>

    @Upsert
    suspend fun upsertApp(app: SeenApp)
}

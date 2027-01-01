package com.msmobile.usagesync.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreDao {
    @Query("SELECT * FROM session WHERE deviceId = :deviceId AND startMs < :end AND endMs > :start ORDER BY startMs, app")
    suspend fun sessions(deviceId: String, start: Long, end: Long): List<SessionEntity>

    @Query("SELECT * FROM session WHERE deviceId = :deviceId AND open = 1")
    suspend fun openSessions(deviceId: String): List<SessionEntity>

    @Query("SELECT MIN(startMs) FROM session WHERE deviceId = :deviceId")
    suspend fun earliestStart(deviceId: String): Long?

    @Query("SELECT DISTINCT app FROM session WHERE deviceId = :deviceId")
    suspend fun apps(deviceId: String): List<String>

    @Query("SELECT MIN(startMs) FROM session WHERE deviceId = :deviceId AND app IN (:apps)")
    suspend fun earliestStartOf(deviceId: String, apps: Set<String>): Long?

    @Query("DELETE FROM session WHERE deviceId = :deviceId AND app IN (:apps)")
    suspend fun deleteApps(deviceId: String, apps: Set<String>)

    @Upsert
    suspend fun upsertSessions(sessions: List<SessionEntity>)

    @Query("DELETE FROM session WHERE deviceId = :deviceId AND startMs >= :start AND startMs < :end")
    suspend fun deleteSessionsStartingIn(deviceId: String, start: Long, end: Long)

    @Query("SELECT * FROM device ORDER BY kind, name")
    suspend fun devices(): List<DeviceEntity>

    @Upsert
    suspend fun upsertDevice(device: DeviceEntity)

    @Query("DELETE FROM device WHERE id = :deviceId")
    suspend fun deleteDevice(deviceId: String)

    @Query("SELECT * FROM remote_file")
    suspend fun remoteFiles(): List<RemoteFileEntity>

    @Upsert
    suspend fun upsertRemoteFile(file: RemoteFileEntity)

    @Query("DELETE FROM remote_file WHERE deviceId = :deviceId")
    suspend fun deleteRemoteFiles(deviceId: String)

    @Query("SELECT * FROM app_name")
    suspend fun appNames(): List<AppNameEntity>

    @Upsert
    suspend fun upsertAppNames(names: List<AppNameEntity>)

    @Query("SELECT * FROM app_state WHERE id = 0")
    suspend fun state(): AppState?

    @Query("SELECT widgetOpacity FROM app_state WHERE id = 0")
    fun widgetOpacity(): Flow<Int?>

    @Upsert
    suspend fun upsertState(state: AppState)
}

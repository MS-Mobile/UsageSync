package com.msmobile.usagesync.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.usage.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionStore @Inject constructor(private val database: AppDatabase) {
    private val dao = database.storeDao()

    /** In percent; follows changes made in the settings. */
    val widgetOpacity: Flow<Int> = dao.widgetOpacity().map { it ?: AppState().widgetOpacity }

    suspend fun state(): AppState = dao.state() ?: AppState()

    suspend fun updateState(transform: (AppState) -> AppState) = transaction {
        dao.upsertState(transform(state()))
    }

    suspend fun sessions(deviceId: String, range: Interval): List<Session> =
        dao.sessions(deviceId, range.start, range.end).map { it.toSession() }

    suspend fun openSessions(deviceId: String): List<Session> = dao.openSessions(deviceId).map { it.toSession() }

    suspend fun earliestStart(deviceId: String): Long? = dao.earliestStart(deviceId)

    suspend fun insert(deviceId: String, sessions: List<Session>) =
        dao.upsertSessions(sessions.map { it.toEntity(deviceId) })

    suspend fun apps(deviceId: String): Set<String> = dao.apps(deviceId).toSet()

    /**
     * Replaces the device's sessions starting at or after [from], drops every session of [ignoredApps] and
     * updates the state, all or nothing. Days that lose a session are marked to be uploaded again.
     */
    suspend fun saveCollected(
        deviceId: String,
        from: Long,
        sessions: List<Session>,
        ignoredApps: Set<String> = emptySet(),
        transform: (AppState) -> AppState,
    ) = transaction {
        dao.deleteSessionsStartingIn(deviceId, from, Long.MAX_VALUE)
        insert(deviceId, sessions)
        val removedFrom = dao.earliestStartOf(deviceId, ignoredApps)
        dao.deleteApps(deviceId, ignoredApps)
        val state = transform(state())
        dao.upsertState(state.copy(dirtyFrom = listOfNotNull(state.dirtyFrom, removedFrom).minOrNull()))
    }

    suspend fun replaceRemoteDay(
        deviceId: String,
        day: Interval,
        sessions: List<Session>,
        appNames: Map<String, String>,
        fileName: String,
        md5: String,
    ) = transaction {
        dao.deleteSessionsStartingIn(deviceId, day.start, day.end)
        insert(deviceId, sessions)
        dao.upsertAppNames(appNames.map { (app, name) -> AppNameEntity(app, name) })
        dao.upsertRemoteFile(RemoteFileEntity(fileName, deviceId, md5))
    }

    /** App names sent by other devices, by package name. */
    suspend fun appNames(): Map<String, String> = dao.appNames().associate { it.app to it.name }

    suspend fun remoteChecksums(): Map<String, String> = dao.remoteFiles().associate { it.name to it.md5 }

    suspend fun devices(): List<Device> = dao.devices().map { Device(it.id, it.name, it.kind, it.updatedAt, it.model) }

    suspend fun saveDevice(device: Device, fileName: String, md5: String) = transaction {
        dao.upsertDevice(DeviceEntity(device.id, device.name, device.kind, device.updatedAt, device.model))
        dao.upsertRemoteFile(RemoteFileEntity(fileName, device.id, md5))
    }

    suspend fun deleteDevice(deviceId: String) = transaction {
        dao.deleteSessionsStartingIn(deviceId, Long.MIN_VALUE, Long.MAX_VALUE)
        dao.deleteRemoteFiles(deviceId)
        dao.deleteDevice(deviceId)
    }

    /** All or nothing. */
    private suspend fun <T> transaction(block: suspend () -> T): T =
        database.useWriterConnection { connection -> connection.immediateTransaction { block() } }

    private fun SessionEntity.toSession() = Session(app, startMs, endMs, open)

    private fun Session.toEntity(deviceId: String) = SessionEntity(deviceId, app, start, end, open)
}

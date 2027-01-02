package com.msmobile.usagesync.sync

import com.msmobile.usagesync.apps.AppCatalog
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.drive.DriveAuthException
import com.msmobile.usagesync.drive.DriveClient
import com.msmobile.usagesync.drive.DriveFile
import com.msmobile.usagesync.drive.DriveFullException
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.util.Logger
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject

/** Exchanges files with the other devices. A device only ever writes its own files. */
class SyncEngine @Inject constructor(
    private val drive: DriveClient,
    private val store: SessionStore,
    private val codec: SyncCodec,
    private val catalog: AppCatalog,
    private val logger: Logger,
) {
    suspend fun sync(own: Device, now: Long): SyncStatus {
        val status = try {
            exchange(own, now)
        } catch (_: DriveAuthException) {
            SyncStatus.NEEDS_SIGN_IN
        } catch (_: DriveFullException) {
            SyncStatus.DRIVE_FULL
        } catch (_: NewerSchemaException) {
            SyncStatus.UPDATE_REQUIRED
        } catch (e: IOException) {
            logger.log("Sync failed", e)
            SyncStatus.NETWORK_ERROR
        }
        val completed = status in COMPLETED
        store.updateState { it.copy(syncStatus = status, lastSyncAt = if (completed) now else it.lastSyncAt) }
        return status
    }

    /** Whether Drive has a device that this one hasn't synced with yet. Only lists the files, so it is cheap. */
    suspend fun hasNewDevice(ownId: String): Boolean {
        val files = try {
            drive.list()
        } catch (_: DriveAuthException) {
            return false
        } catch (_: IOException) {
            return false
        }
        val known = store.devices().map { it.id }.toSet() + ownId
        return files.mapNotNull { FileName.parse(it.name) as? FileName.DeviceInfo }.any { it.deviceId !in known }
    }

    /** Deletes another device's files and its local copy. It returns if that device syncs again. */
    suspend fun removeDevice(deviceId: String) {
        drive.list().filter { FileName.parse(it.name)?.deviceId == deviceId }.forEach { drive.delete(it.id) }
        store.deleteDevice(deviceId)
    }

    private suspend fun exchange(own: Device, now: Long): SyncStatus {
        val remote = newestByName(drive.list(), own.id)
        val ownFiles = remote.filterKeys { it.deviceId == own.id }
        val otherFiles = remote.filterKeys { it.deviceId != own.id }

        if (!store.state().restored) restoreOwnHistory(own.id, ownFiles)
        val isAdded = store.state().isDeviceAdded
        if (isAdded) uploadOwnDays(own.id, ownFiles, now) else deleteOwnFiles(own.id, ownFiles)
        val status = importOthers(otherFiles)
        forgetRemovedDevices(otherFiles.keys)
        if (isAdded) upload(FileName.DeviceInfo(own.id), codec.encodeDevice(own), ownFiles)
        return status
    }

    private suspend fun newestByName(files: List<DriveFile>, ownId: String): Map<FileName, DriveFile> {
        val newest = mutableMapOf<FileName, DriveFile>()
        files.sortedByDescending { it.modifiedTime }.forEach { file ->
            val name = FileName.parse(file.name) ?: return@forEach
            if (name !in newest) newest[name] = file else if (name.deviceId == ownId) drive.delete(file.id)
        }
        return newest
    }

    /** After a reinstall, brings back sessions older than what this install has collected itself. */
    private suspend fun restoreOwnHistory(ownId: String, ownFiles: Map<FileName, DriveFile>) {
        val collectedFrom = store.earliestStart(ownId) ?: Long.MAX_VALUE
        val history = ownFiles.filterKeys { it is FileName.Usage }.values.flatMap { file ->
            try {
                codec.decodeUsage(drive.download(file.id))
            } catch (_: SerializationException) {
                emptyList()
            }
        }
        store.insert(
            ownId,
            history.filter { it.start < collectedFrom }
                .map { it.copy(end = minOf(it.end, collectedFrom), open = false) },
        )
        store.updateState { it.copy(restored = true) }
    }

    private suspend fun uploadOwnDays(ownId: String, ownFiles: Map<FileName, DriveFile>, now: Long) {
        val hasNoUsageOnDrive = ownFiles.keys.none { it is FileName.Usage }
        val from = (if (hasNoUsageOnDrive) store.earliestStart(ownId) else store.state().dirtyFrom) ?: return

        val lastDate = DayRange.utcDate(now)
        var date = DayRange.utcDate(from)
        while (date <= lastDate) {
            val name = FileName.Usage(ownId, date)
            val sessions = store.sessions(ownId, DayRange.utc(date))
            if (sessions.isNotEmpty() || name in ownFiles) {
                val apps = sessions.map { it.app }.distinct()
                val names = apps.mapNotNull { app -> catalog.name(app)?.let { app to it } }.toMap()
                upload(name, codec.encodeUsage(ownId, date, sessions, names), ownFiles)
            }
            date = date.plusDays(1)
        }
        store.updateState { it.copy(dirtyFrom = null) }
    }

    /** The history stays here and is uploaded in full if this device is added again, even if only some files get deleted. */
    private suspend fun deleteOwnFiles(ownId: String, ownFiles: Map<FileName, DriveFile>) {
        val earliest = store.earliestStart(ownId)
        store.updateState { it.copy(dirtyFrom = earliest) }
        ownFiles.values.forEach { drive.delete(it.id) }
    }

    private suspend fun upload(name: FileName, content: String, existing: Map<FileName, DriveFile>) {
        val current = existing[name]
        when {
            current == null -> drive.create(name.value, content)
            current.md5Checksum != md5(content) -> drive.update(current.id, content)
        }
    }

    private suspend fun importOthers(files: Map<FileName, DriveFile>): SyncStatus {
        var status = SyncStatus.OK
        val known = store.remoteChecksums()
        files.filter { (name, file) -> known[name.value] != file.md5Checksum }.forEach { (name, file) ->
            val text = drive.download(file.id)
            try {
                when (name) {
                    is FileName.DeviceInfo -> store.saveDevice(codec.decodeDevice(text), name.value, file.md5Checksum)
                    is FileName.Usage -> store.replaceRemoteDay(
                        deviceId = name.deviceId,
                        day = DayRange.utc(name.date),
                        sessions = codec.decodeUsage(text),
                        appNames = codec.decodeAppNames(text),
                        fileName = name.value,
                        md5 = file.md5Checksum,
                    )
                }
            } catch (_: NewerSchemaException) {
                status = SyncStatus.UPDATE_REQUIRED
            } catch (_: SerializationException) {
                if (status == SyncStatus.OK) status = SyncStatus.UNREADABLE_FILE
            }
        }
        return status
    }

    private suspend fun forgetRemovedDevices(present: Set<FileName>) {
        val presentIds = present.map { it.deviceId }.toSet()
        store.devices().filter { it.id !in presentIds }.forEach { store.deleteDevice(it.id) }
    }

    companion object {
        private val COMPLETED = setOf(SyncStatus.OK, SyncStatus.UNREADABLE_FILE, SyncStatus.UPDATE_REQUIRED)

        fun md5(content: String): String = MessageDigest.getInstance("MD5")
            .digest(content.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}

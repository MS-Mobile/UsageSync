package com.msmobile.usagesync.sync

import com.msmobile.usagesync.drive.DriveClient
import com.msmobile.usagesync.drive.DriveFile

class FakeDrive : DriveClient {
    private data class Stored(val name: String, val content: String, val revision: Int)

    private val files = linkedMapOf<String, Stored>()
    private var revision = 0
    var failure: Exception? = null
    var writes = 0
        private set
    var downloads = 0
        private set

    fun content(name: String): String? = files.values.filter { it.name == name }.maxByOrNull { it.revision }?.content
    fun count(name: String): Int = files.values.count { it.name == name }

    fun put(name: String, content: String) {
        files["id${++revision}"] = Stored(name, content, revision)
    }

    override suspend fun list(): List<DriveFile> {
        failure?.let { throw it }
        return files.map { (id, file) ->
            DriveFile(id, file.name, SyncEngine.md5(file.content), "%08d".format(file.revision))
        }
    }

    override suspend fun download(id: String): String {
        downloads++
        return files.getValue(id).content
    }

    override suspend fun create(name: String, content: String) {
        writes++
        put(name, content)
    }

    override suspend fun update(id: String, content: String) {
        writes++
        files[id] = Stored(files.getValue(id).name, content, ++revision)
    }

    override suspend fun delete(id: String) {
        files -= id
    }
}

package com.msmobile.usagesync.drive

/** Files in this app's hidden Drive folder. Calls throw [DriveAuthException], [DriveFullException] or IOException. */
interface DriveClient {
    suspend fun list(): List<DriveFile>
    suspend fun download(id: String): String
    suspend fun create(name: String, content: String)
    suspend fun update(id: String, content: String)
    suspend fun delete(id: String)
}

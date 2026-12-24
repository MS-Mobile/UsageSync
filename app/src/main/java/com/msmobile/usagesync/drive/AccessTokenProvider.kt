package com.msmobile.usagesync.drive

interface AccessTokenProvider {
    /** Throws [DriveAuthException] when the user must act. */
    suspend fun token(): String
    suspend fun invalidate(token: String)
}

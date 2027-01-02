package com.msmobile.usagesync.drive

/** Keeps the refresh token between runs. */
interface TokenVault {
    fun read(): String?
    fun write(refreshToken: String)
    fun clear()
}

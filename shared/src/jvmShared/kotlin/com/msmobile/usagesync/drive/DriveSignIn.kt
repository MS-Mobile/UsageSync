package com.msmobile.usagesync.drive

interface DriveSignIn {
    /**
     * Asks for access to Google Drive. Returns null once access is granted, or the consent screen the app has to show
     * first. Throws IOException when Google can't be reached or the user refused.
     */
    suspend fun connect(): Consent?
}

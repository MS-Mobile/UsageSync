package com.msmobile.usagesync.sync

enum class SyncStatus {
    NEVER,

    /** Drive was just connected and no sync has finished since. */
    FIRST_SYNC,
    OK,
    NEEDS_SIGN_IN,
    DRIVE_FULL,
    NETWORK_ERROR,
    UNREADABLE_FILE,
    UPDATE_REQUIRED,
    ;

    val isDriveConnected: Boolean
        get() = this != NEVER && this != NEEDS_SIGN_IN
}

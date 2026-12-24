package com.msmobile.usagesync.usage

enum class UsageEventType {
    RESUMED,
    PAUSED,
    STOPPED,

    /** Screen off, lock screen shown or shutdown. */
    CLOSE_ALL,
    STARTUP,
}

package com.msmobile.usagesync.usage

enum class UsageEventType {
    RESUMED,
    PAUSED,
    STOPPED,

    /** Screen off or shutdown. */
    CLOSE_ALL,

    /** The lock screen appeared. */
    LOCKED,
    UNLOCKED,
    STARTUP,
}

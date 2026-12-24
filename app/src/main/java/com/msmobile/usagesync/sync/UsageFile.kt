package com.msmobile.usagesync.sync

import kotlinx.serialization.Serializable

@Serializable
data class UsageFile(val schema: Int, val deviceId: String, val utcDate: String, val sessions: List<Entry>) {
    @Serializable
    data class Entry(val app: String, val start: Long, val end: Long, val open: Boolean)
}

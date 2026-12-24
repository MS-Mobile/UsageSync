package com.msmobile.usagesync.usage

data class UsageEvent(val timestamp: Long, val type: UsageEventType, val app: String, val activity: String)

package com.msmobile.twofold.usage

data class UsageEvent(val timestamp: Long, val type: UsageEventType, val app: String, val activity: String)

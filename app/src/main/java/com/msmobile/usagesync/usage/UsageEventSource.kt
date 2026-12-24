package com.msmobile.usagesync.usage

interface UsageEventSource {
    /** Events in [from, until) ordered by time, or null when they cannot be read right now. */
    fun events(from: Long, until: Long): List<UsageEvent>?

    fun ignoredApps(): Set<String>
}

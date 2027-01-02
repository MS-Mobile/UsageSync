package com.msmobile.usagesync.usage

interface UsageEventSource {
    /** Events in [from, until) ordered by time, or null when they cannot be read right now. */
    suspend fun events(from: Long, until: Long): List<UsageEvent>?

    /** Those of [apps] that are part of the system rather than something the user chose to open. */
    fun ignoredApps(apps: Set<String>): Set<String>
}

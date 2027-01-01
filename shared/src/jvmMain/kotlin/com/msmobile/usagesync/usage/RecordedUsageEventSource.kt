package com.msmobile.usagesync.usage

import javax.inject.Inject

class RecordedUsageEventSource @Inject constructor(
    private val dao: RecorderDao,
    private val monitor: UsageMonitor,
) : UsageEventSource {
    override suspend fun events(from: Long, until: Long): List<UsageEvent> =
        dao.events(from, until).map { UsageEvent(it.timestamp, it.type, it.app, activity = "") }

    override fun ignoredApps(apps: Set<String>): Set<String> = apps intersect monitor.systemApps
}

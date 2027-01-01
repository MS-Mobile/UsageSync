package com.msmobile.usagesync.refresh

import com.msmobile.usagesync.sync.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RefreshPolicyTest {
    @Test
    fun `only a network error is tried again, three times`() {
        assertEquals(listOf(true, true, true, false), (0..3).map { RefreshPolicy.shouldRetry(SyncStatus.NETWORK_ERROR, it) })
        assertFalse(RefreshPolicy.shouldRetry(SyncStatus.DRIVE_FULL, 0))
    }
}

package com.msmobile.usagesync.storage

import android.app.Application
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.usage.Session
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android opens the database with its own SQLite, not the one the tests in `:shared` use. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SessionStoreAndroidTest {
    private val store = testStore()

    @Test
    fun `a failed update leaves the sessions as they were`() = runBlocking {
        store.insert("me", listOf(Session("a", 1, 5)))
        assertThrows(IllegalStateException::class.java) {
            runBlocking { store.saveCollected("me", 0, emptyList()) { error("fails after deleting") } }
        }
        assertEquals(listOf(Session("a", 1, 5)), store.sessions("me", Interval(0, 10)))
    }
}

package com.msmobile.usagesync.device

import com.msmobile.usagesync.storage.AppState
import com.msmobile.usagesync.storage.SessionStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class OwnDeviceTest {
    /** A different ID would make this device appear twice after an update. */
    @Test
    fun `id is the start of the SHA-256 of the raw id`() {
        assertEquals("ba7816bf8f01cfea", createOwnDevice(rawId = "abc").id)
    }

    @Test
    fun `current uses the platform's name until the user chooses one`() = runBlocking {
        assertEquals("Pixel", createOwnDevice(chosenName = null).current().name)
        assertEquals("Mine", createOwnDevice(chosenName = "Mine").current().name)
    }

    private fun createOwnDevice(rawId: String = "abc", chosenName: String? = null): OwnDevice {
        val identity = mock<DeviceIdentity> {
            on { this.rawId } doReturn rawId
            on { defaultName } doReturn "Pixel"
            on { kind } doReturn DeviceKind.PHONE
        }
        val store = mock<SessionStore> { onBlocking { state() } doReturn AppState(deviceName = chosenName) }
        return OwnDevice(identity, store)
    }
}

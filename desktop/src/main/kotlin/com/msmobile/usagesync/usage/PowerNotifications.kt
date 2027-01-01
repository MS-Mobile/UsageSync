package com.msmobile.usagesync.usage

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions

/** The part of user32 that JNA doesn't declare. */
@Suppress("FunctionName") // Must match the Windows function.
interface PowerNotifications : StdCallLibrary {
    fun RegisterPowerSettingNotification(recipient: WinNT.HANDLE, setting: Guid.GUID, flags: Int): Pointer?

    companion object {
        val INSTANCE: PowerNotifications =
            Native.load("user32", PowerNotifications::class.java, W32APIOptions.DEFAULT_OPTIONS)

        /** GUID_CONSOLE_DISPLAY_STATE: 0 is off, 1 is on, 2 is dimmed. */
        val DISPLAY_STATE = Guid.GUID("{6FE69556-704A-47A0-8F24-C28D936FDA47}")
    }
}

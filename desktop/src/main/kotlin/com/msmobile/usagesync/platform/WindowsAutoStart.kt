package com.msmobile.usagesync.platform

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Only an installed app has a file to open. */
@Singleton
class WindowsAutoStart @Inject constructor() : AutoStart {
    private val command = System.getProperty("jpackage.app-path")?.let { "\"$it\" $BACKGROUND" }
    private val _isEnabled = MutableStateFlow(read())
    override val isEnabled: StateFlow<Boolean?> = _isEnabled

    override fun setEnabled(isEnabled: Boolean) {
        if (command == null) return
        if (isEnabled) {
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME, command)
        } else if (read() == true) {
            Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME)
        }
        _isEnabled.value = read()
    }

    private fun read(): Boolean? =
        command?.let { Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME) }

    companion object {
        /** Starts without opening the window. */
        const val BACKGROUND = "--background"
        private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
        private const val NAME = "UsageSync"
    }
}

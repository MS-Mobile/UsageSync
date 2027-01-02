package com.msmobile.usagesync

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Opens the app when the user signs in to Windows. Only an installed app has a file to open. */
@Singleton
class AutoStart @Inject constructor() {
    private val command = System.getProperty("jpackage.app-path")?.let { "\"$it\" $BACKGROUND" }
    private val _isEnabled = MutableStateFlow(read())
    val isAvailable = command != null
    val isEnabled: StateFlow<Boolean> = _isEnabled

    fun setEnabled(isEnabled: Boolean) {
        if (isEnabled && command != null) {
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME, command)
        } else if (!isEnabled && read()) {
            Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME)
        }
        _isEnabled.value = read()
    }

    private fun read(): Boolean = Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME)

    companion object {
        /** Starts without opening the window. */
        const val BACKGROUND = "--background"
        private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
        private const val NAME = "UsageSync"
    }
}

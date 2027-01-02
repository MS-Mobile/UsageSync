package com.msmobile.usagesync.device

import com.msmobile.usagesync.AppDirectories
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.platform.win32.WinReg
import javax.inject.Inject

class WindowsDeviceIdentity @Inject constructor(directories: AppDirectories) : DeviceIdentity {
    /** The ID Windows got when it was installed. A development build must not write to the real files. */
    override val rawId: String = Advapi32Util.registryGetStringValue(
        WinReg.HKEY_LOCAL_MACHINE,
        "SOFTWARE\\Microsoft\\Cryptography",
        "MachineGuid",
        WinNT.KEY_READ or WinNT.KEY_WOW64_64KEY,
    ) + if (directories.isInstalled) "" else "-dev"

    override val defaultName: String = System.getenv("COMPUTERNAME") ?: "Windows"

    /** On a computer built from parts, this is the mainboard. */
    override val model: String? =
        if (Advapi32Util.registryValueExists(WinReg.HKEY_LOCAL_MACHINE, BIOS_KEY, MODEL)) {
            Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, BIOS_KEY, MODEL).trim().ifEmpty { null }
        } else {
            null
        }

    override val kind = DeviceKind.COMPUTER

    private companion object {
        const val BIOS_KEY = "HARDWARE\\DESCRIPTION\\System\\BIOS"
        const val MODEL = "SystemProductName"
    }
}

package com.msmobile.usagesync.drive

import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.Win32Exception
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes

/** Encrypted by Windows, so that only this Windows user can read it. */
class EncryptedTokenVault(private val file: Path) : TokenVault {
    override fun read(): String? = try {
        if (file.exists()) Crypt32Util.cryptUnprotectData(file.readBytes()).decodeToString() else null
    } catch (_: Win32Exception) {
        // Written by another Windows user or on another computer.
        null
    }

    override fun write(refreshToken: String) {
        Files.createDirectories(file.parent)
        file.writeBytes(Crypt32Util.cryptProtectData(refreshToken.encodeToByteArray()))
    }

    override fun clear() {
        file.deleteIfExists()
    }
}

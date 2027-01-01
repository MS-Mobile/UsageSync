package com.msmobile.usagesync.apps

import com.sun.jna.Memory
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.Version
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.io.File
import javax.inject.Inject

/** Finds the program behind the window in use. */
class ForegroundAppReader @Inject constructor() {
    fun read(): SeenApp? = User32.INSTANCE.GetForegroundWindow()?.let(::appOf)

    fun appOf(window: HWND): SeenApp? {
        if (className(window) in SHELL_WINDOWS) return null
        val path = processPath(window) ?: return null
        val isStoreApp = File(path).name.equals(STORE_APP_FRAME, ignoreCase = true)
        val file = File(if (isStoreApp) storeAppPath(window) ?: path else path)
        return SeenApp(file.name.lowercase(), description(file.path) ?: file.nameWithoutExtension, file.path)
    }

    /** Some Store apps run inside a frame that belongs to Windows: the app itself owns a window within it. */
    private fun storeAppPath(frame: HWND): String? {
        var path: String? = null
        val visitor = WinUser.WNDENUMPROC { child, _ ->
            path = processPath(child)?.takeUnless { File(it).name.equals(STORE_APP_FRAME, ignoreCase = true) }
            path == null
        }
        User32.INSTANCE.EnumChildWindows(frame, visitor, null)
        return path
    }

    private fun className(window: HWND): String {
        val buffer = CharArray(256)
        return String(buffer, 0, User32.INSTANCE.GetClassName(window, buffer, buffer.size).coerceAtLeast(0))
    }

    private fun processPath(window: HWND): String? {
        val processId = IntByReference()
        User32.INSTANCE.GetWindowThreadProcessId(window, processId)
        val access = WinNT.PROCESS_QUERY_LIMITED_INFORMATION
        val process = Kernel32.INSTANCE.OpenProcess(access, false, processId.value) ?: return null
        return try {
            val buffer = CharArray(1024)
            val length = IntByReference(buffer.size)
            val found = Kernel32.INSTANCE.QueryFullProcessImageName(process, 0, buffer, length)
            if (found) String(buffer, 0, length.value) else null
        } finally {
            Kernel32.INSTANCE.CloseHandle(process)
        }
    }

    /** The name shown in Task Manager, such as "Google Chrome". */
    private fun description(path: String): String? {
        val api = Version.INSTANCE
        val size = api.GetFileVersionInfoSize(path, IntByReference())
        if (size == 0) return null
        val info = Memory(size.toLong())
        if (!api.GetFileVersionInfo(path, 0, size, info)) return null

        val value = PointerByReference()
        val length = IntByReference()
        if (!api.VerQueryValue(info, "\\VarFileInfo\\Translation", value, length) || length.value < 4) return null
        val language = value.value.getShort(0).toInt() and 0xffff
        val codePage = value.value.getShort(2).toInt() and 0xffff
        val key = "\\StringFileInfo\\%04x%04x\\FileDescription".format(language, codePage)
        if (!api.VerQueryValue(info, key, value, length) || length.value == 0) return null
        return value.value.getWideString(0).trim().ifEmpty { null }
    }

    private companion object {
        const val STORE_APP_FRAME = "ApplicationFrameHost.exe"

        /** The desktop, the taskbar and the Alt+Tab view. All belong to explorer.exe, like File Explorer windows. */
        val SHELL_WINDOWS = setOf(
            "Progman",
            "WorkerW",
            "Shell_TrayWnd",
            "Shell_SecondaryTrayWnd",
            "XamlExplorerHostIslandWindow",
        )
    }
}

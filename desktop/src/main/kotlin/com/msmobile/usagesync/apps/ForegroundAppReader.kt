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

/** Finds the program behind the window in use, or nothing when that window is not an app the user opened. */
class ForegroundAppReader @Inject constructor() {
    fun read(): SeenApp? =
        User32.INSTANCE.GetForegroundWindow()?.takeIf(User32.INSTANCE::IsWindowVisible)?.let(::appOf)

    /** [window] may still be invisible: Windows brings a new window to the front just before showing it. */
    fun appOf(window: HWND): SeenApp? {
        // A dialog counts for the app that opened it, even when another program draws it.
        val main = User32.INSTANCE.GetAncestor(window, WinUser.GA_ROOTOWNER) ?: window
        if (isPartOfWindows(main)) return null
        if (processId(main) == ProcessHandle.current().pid().toInt()) return OWN_APP
        val path = processPath(main) ?: return null
        val isStoreApp = File(path).name.equals(STORE_APP_FRAME, ignoreCase = true)
        // A Store app that is still opening has only the frame.
        val file = File(if (isStoreApp) storeAppPath(main) ?: return null else path)
        return SeenApp(file.name.lowercase(), description(file.path) ?: file.nameWithoutExtension, file.path)
    }

    /**
     * Tells by the window, not by the program. Windows leaves tool windows out of the taskbar and Alt+Tab: overlays, the
     * desktop, the taskbar itself. Start, Search, notifications and the lock screen are bare core windows, while a Store
     * app always has a frame around its own.
     */
    private fun isPartOfWindows(window: HWND): Boolean {
        val style = User32.INSTANCE.GetWindowLong(window, WinUser.GWL_EXSTYLE)
        val isTool = style and (WS_EX_TOOLWINDOW or WS_EX_NOACTIVATE) != 0 && style and WS_EX_APPWINDOW == 0
        return isTool || className(window) == CORE_WINDOW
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

    private fun processId(window: HWND): Int =
        IntByReference().also { User32.INSTANCE.GetWindowThreadProcessId(window, it) }.value

    private fun processPath(window: HWND): String? {
        val access = WinNT.PROCESS_QUERY_LIMITED_INFORMATION
        val process = Kernel32.INSTANCE.OpenProcess(access, false, processId(window)) ?: return null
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
        const val CORE_WINDOW = "Windows.UI.Core.CoreWindow"
        const val WS_EX_TOOLWINDOW = 0x00000080
        const val WS_EX_APPWINDOW = 0x00040000
        const val WS_EX_NOACTIVATE = 0x08000000

        /** Run from Gradle, this app's program is java.exe. */
        val OWN_APP = SeenApp("usagesync.exe", "UsageSync", ProcessHandle.current().info().command().orElse(""))
    }
}

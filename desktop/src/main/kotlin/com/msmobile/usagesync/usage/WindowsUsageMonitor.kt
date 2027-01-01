package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.ForegroundAppReader
import com.msmobile.usagesync.apps.SeenApp
import com.msmobile.usagesync.util.DateTimeProvider
import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.PowrProf
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.platform.win32.Wtsapi32
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.thread

/** Turns Windows notifications into [UsageSignal]s. Windows delivers them to the thread that registered for them. */
@Singleton
class WindowsUsageMonitor @Inject constructor(
    private val reader: ForegroundAppReader,
    private val dateTimeProvider: DateTimeProvider,
) : UsageMonitor {
    override val systemApps = setOf(
        "applicationframehost.exe",
        "consent.exe",
        "lockapp.exe",
        "logonui.exe",
        "searchhost.exe",
        "shellexperiencehost.exe",
        "shellhost.exe",
        "startmenuexperiencehost.exe",
        "textinputhost.exe",
    )

    // Windows keeps only a native pointer to these, so they must stay referenced here or they are garbage collected.
    private var windowProcedure: WinUser.WindowProc? = null
    private var foregroundHook: WinUser.WinEventProc? = null

    override fun currentApp(): SeenApp? = reader.read()

    /** Windows counts in milliseconds since it started, in 32 bits. Subtracting is right even after an overflow. */
    override fun lastInput(): Long {
        val info = WinUser.LASTINPUTINFO()
        check(User32.INSTANCE.GetLastInputInfo(info)) { "GetLastInputInfo failed: ${Kernel32.INSTANCE.GetLastError()}" }
        return now() - (Kernel32.INSTANCE.GetTickCount() - info.dwTime)
    }

    override fun isDisplayKeptOn(): Boolean = Memory(Int.SIZE_BYTES.toLong()).use { state ->
        val status = PowrProf.INSTANCE
            .CallNtPowerInformation(SYSTEM_EXECUTION_STATE, null, 0, state, Int.SIZE_BYTES)
        check(status == 0) { "CallNtPowerInformation failed: $status" }
        state.getInt(0) and ES_DISPLAY_REQUIRED != 0
    }

    override fun start(onSignal: (UsageSignal) -> Unit) {
        thread(name = "windows-events", isDaemon = true) {
            registerWindow(onSignal)
            registerForegroundHook(onSignal)
            onSignal(UsageSignal.ForegroundChanged(now(), currentApp()))

            val message = WinUser.MSG()
            while (User32.INSTANCE.GetMessage(message, null, 0, 0) > 0) {
                User32.INSTANCE.TranslateMessage(message)
                User32.INSTANCE.DispatchMessage(message)
            }
        }
    }

    private fun registerForegroundHook(onSignal: (UsageSignal) -> Unit) {
        val hook = WinUser.WinEventProc { _, _, window, _, _, _, _ ->
            onSignal(UsageSignal.ForegroundChanged(now(), window?.let(reader::appOf)))
        }
        foregroundHook = hook
        val handle = User32.INSTANCE.SetWinEventHook(
            EVENT_SYSTEM_FOREGROUND, EVENT_SYSTEM_FOREGROUND, null, hook, 0, 0, WINEVENT_OUTOFCONTEXT,
        )
        checkNotNull(handle) { "SetWinEventHook failed: ${Kernel32.INSTANCE.GetLastError()}" }
    }

    /** A window that is never shown, because lock and display changes are sent to windows. */
    private fun registerWindow(onSignal: (UsageSignal) -> Unit) {
        val procedure = object : WinUser.WindowProc {
            override fun callback(window: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT {
                signalOf(message, wParam.toInt(), lParam)?.let(onSignal)
                return User32.INSTANCE.DefWindowProc(window, message, wParam, lParam)
            }
        }
        windowProcedure = procedure
        val module = Kernel32.INSTANCE.GetModuleHandle(null)
        val windowClass = WinUser.WNDCLASSEX().apply {
            hInstance = module
            lpfnWndProc = procedure
            lpszClassName = WINDOW_CLASS
        }
        User32.INSTANCE.RegisterClassEx(windowClass)
        val window = User32.INSTANCE.CreateWindowEx(0, WINDOW_CLASS, "", 0, 0, 0, 0, 0, null, null, module, null)
        checkNotNull(window) { "CreateWindowEx failed: ${Kernel32.INSTANCE.GetLastError()}" }
        Wtsapi32.INSTANCE.WTSRegisterSessionNotification(window, Wtsapi32.NOTIFY_FOR_THIS_SESSION)
        PowerNotifications.INSTANCE.RegisterPowerSettingNotification(window, PowerNotifications.DISPLAY_STATE, 0)
    }

    /** Display changes are the only power setting registered, so its GUID needs no check. */
    private fun signalOf(message: Int, wParam: Int, lParam: LPARAM): UsageSignal? = when {
        message == WM_WTSSESSION_CHANGE && wParam == WTS_SESSION_LOCK -> UsageSignal.Locked(now())
        message == WM_WTSSESSION_CHANGE && wParam == WTS_SESSION_UNLOCK -> UsageSignal.Unlocked(now())
        message == WM_POWERBROADCAST && wParam == PBT_POWERSETTINGCHANGE -> {
            val isOff = Pointer(lParam.toLong()).getInt(POWER_SETTING_DATA_OFFSET) == 0
            if (isOff) UsageSignal.DisplayOff(now()) else UsageSignal.DisplayOn(now())
        }
        else -> null
    }

    private fun now(): Long = dateTimeProvider.nowDate().time

    private companion object {
        const val WINDOW_CLASS = "UsageSyncEvents"
        const val EVENT_SYSTEM_FOREGROUND = 0x0003
        const val WINEVENT_OUTOFCONTEXT = 0x0000
        const val WM_POWERBROADCAST = 0x0218
        const val PBT_POWERSETTINGCHANGE = 0x8013
        const val WM_WTSSESSION_CHANGE = 0x02B1
        const val WTS_SESSION_LOCK = 0x7
        const val WTS_SESSION_UNLOCK = 0x8
        const val SYSTEM_EXECUTION_STATE = 16
        const val ES_DISPLAY_REQUIRED = 0x2

        /** POWERBROADCAST_SETTING: a 16-byte GUID and a 4-byte length come before the value. */
        const val POWER_SETTING_DATA_OFFSET = 20L
    }
}

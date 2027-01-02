package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp

/** The only thing a desktop system has to provide for usage to be recorded. */
interface UsageMonitor {
    /** The app in use, or null when the window in use belongs to the system or is an overlay. */
    fun currentApp(): SeenApp?

    /** When the mouse, keyboard or touchscreen was last used. Never what was typed. */
    fun lastInput(): Long

    /** Whether a program asks for the display to stay on, as video players do. */
    fun isDisplayKeptOn(): Boolean

    /** Calls [onSignal] from any thread, starting with the app in use. */
    fun start(onSignal: (UsageSignal) -> Unit)
}

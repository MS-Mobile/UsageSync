package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp

/** The only thing a desktop system has to provide for usage to be recorded. */
interface UsageMonitor {
    /** Parts of the system that take the focus by themselves or only lead to another app. */
    val systemApps: Set<String>

    fun currentApp(): SeenApp?

    /** When the mouse, keyboard or touchscreen was last used. Never what was typed. */
    fun lastInput(): Long

    /** Whether a program asks for the display to stay on, as video players do. */
    fun isDisplayKeptOn(): Boolean

    /** Calls [onSignal] from any thread, starting with the app in use. */
    fun start(onSignal: (UsageSignal) -> Unit)
}

package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp

/** Something Windows reported at [at]. */
sealed interface UsageSignal {
    val at: Long

    /** [app] is null while the desktop, the taskbar, Start or an overlay has the focus. */
    data class ForegroundChanged(override val at: Long, val app: SeenApp?) : UsageSignal
    data class Locked(override val at: Long) : UsageSignal
    data class Unlocked(override val at: Long) : UsageSignal
    data class DisplayOff(override val at: Long) : UsageSignal
    data class DisplayOn(override val at: Long) : UsageSignal

    /**
     * Sent every 10 seconds, to notice that nobody is there, the computer slept or the app was killed. [lastInput] is
     * when the mouse or keyboard was last used. A program that plays a video keeps the display on.
     */
    data class Tick(override val at: Long, val lastInput: Long, val isDisplayKeptOn: Boolean) : UsageSignal
}

package com.msmobile.usagesync.platform

import kotlinx.coroutines.flow.StateFlow

/** Opens the app when the user signs in to the computer. */
interface AutoStart {
    /** Null where the app can't change this, so no screen offers it. */
    val isEnabled: StateFlow<Boolean?>

    fun setEnabled(isEnabled: Boolean)
}

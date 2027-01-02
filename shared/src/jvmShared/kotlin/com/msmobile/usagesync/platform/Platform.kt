package com.msmobile.usagesync.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.msmobile.usagesync.drive.Consent

/** What a screen asks the system to do. It decides nothing: which buttons exist is up to the ViewModels. */
interface Platform {
    fun open(page: SystemPage)
    suspend fun addWidget()
    fun showMessage(text: String)

    /** Returns the action that shows a consent screen. [onResult] receives whether the user agreed. */
    @Composable
    fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit
}

val LocalPlatform = staticCompositionLocalOf<Platform> { error("No Platform provided") }

package com.msmobile.usagesync.platform

import androidx.compose.runtime.Composable

/** Handles the system's back gesture. A platform without one never calls [onBack]. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

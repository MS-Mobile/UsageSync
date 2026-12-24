package com.msmobile.usagesync.apps

import androidx.compose.ui.graphics.ImageBitmap

/** Time spent in one app today. [icon] is null when the app isn't installed on this device. */
data class AppUsage(val app: String, val name: String, val icon: ImageBitmap?, val time: Long)

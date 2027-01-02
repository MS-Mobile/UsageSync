package com.msmobile.usagesync.apps

import androidx.compose.ui.graphics.ImageBitmap

/** Names and icons of the apps installed on this device; null for any other app. */
interface AppCatalog {
    fun name(app: String): String?

    fun icon(app: String): ImageBitmap?
}

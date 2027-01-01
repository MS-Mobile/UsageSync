package com.msmobile.usagesync.apps

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemAppCatalog @Inject constructor(@ApplicationContext context: Context) : AppCatalog {
    private val packages = context.packageManager

    override fun name(app: String): String? = find(app)?.let { packages.getApplicationLabel(it).toString() }

    override fun icon(app: String): ImageBitmap? =
        find(app)?.let { packages.getApplicationIcon(it).toBitmap(ICON_SIZE, ICON_SIZE).asImageBitmap() }

    private fun find(app: String): ApplicationInfo? = try {
        packages.getApplicationInfo(app, 0)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        const val ICON_SIZE = 120
    }
}

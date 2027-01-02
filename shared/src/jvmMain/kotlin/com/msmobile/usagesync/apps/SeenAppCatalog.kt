package com.msmobile.usagesync.apps

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.msmobile.usagesync.usage.RecorderDao
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import javax.swing.filechooser.FileSystemView

/** Every program seen in use on this computer. */
@Singleton
class SeenAppCatalog @Inject constructor(private val dao: RecorderDao) : AppCatalog {
    private val apps = ConcurrentHashMap<String, SeenApp>()

    suspend fun load() = dao.apps().forEach { apps[it.app] = it }

    suspend fun remember(app: SeenApp) {
        if (apps.put(app.app, app) != app) dao.upsertApp(app)
    }

    override fun name(app: String): String? = apps[app]?.name

    override fun icon(app: String): ImageBitmap? {
        val file = apps[app]?.path?.let(::File)?.takeIf { it.exists() } ?: return null
        val icon = FileSystemView.getFileSystemView().getSystemIcon(file, ICON_SIZE, ICON_SIZE) ?: return null
        val image = BufferedImage(icon.iconWidth, icon.iconHeight, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        icon.paintIcon(null, graphics, 0, 0)
        graphics.dispose()
        return image.toComposeImageBitmap()
    }

    private companion object {
        const val ICON_SIZE = 64
    }
}

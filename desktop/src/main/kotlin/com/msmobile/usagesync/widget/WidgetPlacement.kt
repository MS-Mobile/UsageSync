package com.msmobile.usagesync.widget

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogState
import androidx.compose.ui.window.WindowPosition
import com.msmobile.usagesync.AppDirectories
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.path.exists
import kotlin.io.path.inputStream
import kotlin.io.path.outputStream

/** Whether the widget is on the desktop, and where. Android's launcher remembers the same for its widgets. */
@Singleton
class WidgetPlacement @Inject constructor(directories: AppDirectories) {
    private val file = directories.data.resolve("widget.properties")
    private val saved = Properties().apply { if (file.exists()) file.inputStream().use(::load) }

    var isShown by mutableStateOf(saved.getProperty("shown").toBoolean())
        private set

    val window = DialogState(
        position = position(),
        size = DpSize(number("width", 300f).dp, number("height", 160f).dp),
    )

    fun show(isShown: Boolean) {
        this.isShown = isShown
        save()
    }

    fun save() {
        saved.setProperty("shown", isShown.toString())
        saved.setProperty("x", window.position.x.value.toString())
        saved.setProperty("y", window.position.y.value.toString())
        saved.setProperty("width", window.size.width.value.toString())
        saved.setProperty("height", window.size.height.value.toString())
        file.outputStream().use { saved.store(it, null) }
    }

    private fun position(): WindowPosition {
        val x = number("x", Float.NaN)
        val y = number("y", Float.NaN)
        return if (x.isNaN() || y.isNaN()) WindowPosition.PlatformDefault else WindowPosition(x.dp, y.dp)
    }

    private fun number(name: String, default: Float): Float = saved.getProperty(name)?.toFloatOrNull() ?: default
}

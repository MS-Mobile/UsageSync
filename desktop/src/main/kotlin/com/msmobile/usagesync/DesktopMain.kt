package com.msmobile.usagesync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.msmobile.usagesync.di.DaggerDesktopComponent
import com.msmobile.usagesync.di.DesktopComponent
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.tray_autostart
import com.msmobile.usagesync.resources.tray_open
import com.msmobile.usagesync.resources.tray_quit
import com.msmobile.usagesync.resources.tray_refresh
import com.msmobile.usagesync.resources.tray_widget
import com.msmobile.usagesync.resources.widget_today
import com.msmobile.usagesync.ui.theme.PhoneOchre
import com.msmobile.usagesync.ui.theme.TabletBlue
import com.msmobile.usagesync.widget.WidgetTarget
import com.msmobile.usagesync.widget.WidgetWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

fun main(args: Array<String>) {
    val directories = AppDirectories.current()
    val lockFile = directories.data.resolve("lock")
    // Two running copies would record everything twice. An unreferenced channel is closed, so keep it for the whole run.
    FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
        if (channel.tryLock() != null) runApp(directories, isWindowOpen = AutoStart.BACKGROUND !in args)
    }
}

private fun runApp(directories: AppDirectories, isWindowOpen: Boolean) {
    val component = DaggerDesktopComponent.factory().create(directories)
    val placement = component.widgetPlacement()
    val model = component.widgetModel()
    application {
        LaunchedEffect(Unit) { withContext(Dispatchers.Default) { component.recordingService().run() } }
        LaunchedEffect(Unit) { withContext(Dispatchers.Default) { component.refreshLoop().run() } }
        LaunchedEffect(Unit) {
            snapshotFlow { placement.window.position to placement.window.size }.drop(1).collectLatest {
                delay(500) // Dragging changes it many times.
                placement.save()
            }
        }
        val content by remember { model.content }.collectAsState(null)
        var isOpen by remember { mutableStateOf(isWindowOpen) }
        var openApps by remember { mutableStateOf(false) }
        var timesOpened by remember { mutableIntStateOf(0) }
        val open: () -> Unit = {
            isOpen = true
            timesOpened++
        }

        if (isOpen) {
            val windowState = rememberWindowState()
            Window(onCloseRequest = { isOpen = false }, state = windowState, title = "UsageSync", icon = TrayIcon) {
                // The window may already be open, but minimized or behind others.
                LaunchedEffect(timesOpened) {
                    windowState.isMinimized = false
                    window.toFront()
                }
                Main(component, component.platform(), openApps, onAppsOpened = { openApps = false })
            }
        }
        content?.takeIf { placement.isShown }?.let {
            WidgetWindow(it.state, it.opacity, placement.window, onOpen = { target ->
                openApps = target == WidgetTarget.APPS
                open()
            })
        }
        AppTray(component, total = content?.state?.combined, onOpen = open)
    }
}

@Composable
private fun ApplicationScope.AppTray(component: DesktopComponent, total: String?, onOpen: () -> Unit) {
    val autoStart = remember { component.autoStart() }
    val placement = component.widgetPlacement()
    var opensAtLogin by remember { mutableStateOf(autoStart.isEnabled()) }
    val open = stringResource(Res.string.tray_open)
    val refresh = stringResource(Res.string.tray_refresh)
    val widget = stringResource(Res.string.tray_widget)
    val atSignIn = stringResource(Res.string.tray_autostart)
    val quit = stringResource(Res.string.tray_quit)
    Tray(
        icon = TrayIcon,
        state = component.trayState(),
        tooltip = "${stringResource(Res.string.widget_today)}: ${total ?: "…"}",
        onAction = onOpen,
        menu = {
            Item(open, onClick = onOpen)
            Item(refresh, onClick = component.refreshLoop()::refreshNow)
            CheckboxItem(widget, checked = placement.isShown, onCheckedChange = placement::show)
            if (autoStart.isAvailable) {
                CheckboxItem(atSignIn, checked = opensAtLogin, onCheckedChange = {
                    autoStart.setEnabled(it)
                    opensAtLogin = autoStart.isEnabled()
                })
            }
            Item(quit, onClick = ::exitApplication)
        },
    )
}

/** The overlapping phone and tablet from the logo. */
private object TrayIcon : Painter() {
    override val intrinsicSize = Size(32f, 32f)

    override fun DrawScope.onDraw() {
        val shape = CornerRadius(size.width * 0.12f)
        drawRoundRect(TabletBlue, Offset(size.width * 0.3f, 0f), Size(size.width * 0.7f, size.height * 0.8f), shape)
        drawRoundRect(PhoneOchre, Offset(0f, size.height * 0.3f), Size(size.width * 0.45f, size.height * 0.7f), shape)
    }
}

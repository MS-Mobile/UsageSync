package com.msmobile.usagesync.widget

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.DialogState
import androidx.compose.ui.window.DialogWindow
import com.msmobile.usagesync.today.TodayUiState
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Window

/** The shared widget in a window without a frame. It moves by dragging and is resized at its edges. */
@Composable
fun WidgetWindow(state: TodayUiState, opacity: Int, window: DialogState, onOpen: (WidgetTarget) -> Unit) {
    DialogWindow(onCloseRequest = {}, state = window, title = "UsageSync", undecorated = true, transparent = true) {
        val frame = this.window
        LaunchedEffect(frame) { frame.attachToDesktop() }
        val drag = Modifier.pointerInput(Unit) {
            var grip = Point()
            detectDragGestures(
                onDragStart = {
                    val mouse = MouseInfo.getPointerInfo().location
                    grip = Point(mouse.x - frame.x, mouse.y - frame.y)
                },
            ) { change, _ ->
                change.consume()
                val mouse = MouseInfo.getPointerInfo().location
                frame.setLocation(mouse.x - grip.x, mouse.y - grip.y)
            }
        }
        CompositionLocalProvider(LocalWidgetClick provides onOpen) {
            Box(Modifier.fillMaxSize().then(drag)) { TotalsWidgetContent(state, window.size, opacity) }
        }
    }
}

/** "Show desktop" hides every window except those the desktop owns. */
private fun Window.attachToDesktop() {
    val desktop = User32.INSTANCE.FindWindow("Progman", null) ?: return
    User32.INSTANCE.SetWindowLongPtr(HWND(Native.getWindowPointer(this)), GWLP_HWNDPARENT, desktop.pointer)
}

private const val GWLP_HWNDPARENT = -8

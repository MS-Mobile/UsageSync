package com.msmobile.usagesync.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.TrayState
import com.msmobile.usagesync.AutoStart
import com.msmobile.usagesync.drive.Consent
import com.msmobile.usagesync.widget.WidgetPlacement
import javax.inject.Inject

class DesktopPlatform @Inject constructor(
    private val tray: TrayState,
    private val placement: WidgetPlacement,
    private val autoStart: AutoStart,
) : Platform {
    /** Windows has no page for autostart, so this turns it on. Screens offer no other page here. */
    override fun open(page: SystemPage) {
        if (page == SystemPage.AUTOSTART) autoStart.setEnabled(true)
    }

    override suspend fun addWidget() = placement.show(true)

    override fun showMessage(text: String) = tray.sendNotification(Notification("UsageSync", text))

    /** The browser shows Google's consent page. */
    @Composable
    override fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit = {}
}

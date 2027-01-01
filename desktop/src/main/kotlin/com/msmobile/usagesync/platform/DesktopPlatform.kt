package com.msmobile.usagesync.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.TrayState
import com.msmobile.usagesync.drive.Consent
import com.msmobile.usagesync.widget.WidgetPlacement
import javax.inject.Inject

class DesktopPlatform @Inject constructor(
    private val tray: TrayState,
    private val placement: WidgetPlacement,
) : Platform {
    /** Nothing in Windows needs to be allowed, so no screen offers this. */
    override fun open(page: SystemPage) = Unit

    override suspend fun addWidget() = placement.show(true)

    override fun showMessage(text: String) = tray.sendNotification(Notification("UsageSync", text))

    /** The browser shows Google's consent page. */
    @Composable
    override fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit = {}
}

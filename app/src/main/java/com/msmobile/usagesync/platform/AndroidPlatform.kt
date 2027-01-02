package com.msmobile.usagesync.platform

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.msmobile.usagesync.drive.Consent
import com.msmobile.usagesync.drive.GoogleAuthorization
import com.msmobile.usagesync.drive.GoogleConsent
import com.msmobile.usagesync.util.SystemSettings
import com.msmobile.usagesync.widget.TotalsWidgetReceiver

class AndroidPlatform(
    private val context: Context,
    private val authorization: GoogleAuthorization,
) : Platform {
    private val settings = SystemSettings(context)

    override fun open(page: SystemPage) = when (page) {
        SystemPage.USAGE_ACCESS -> settings.usageAccess()
        SystemPage.BATTERY -> settings.battery()
        SystemPage.AUTOSTART -> settings.autostart()
        SystemPage.DATE_TIME -> settings.dateTime()
    }

    override suspend fun addWidget() {
        GlanceAppWidgetManager(context).requestPinGlanceAppWidget(TotalsWidgetReceiver::class.java)
    }

    override fun showMessage(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    @Composable
    override fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            onResult(authorization.isGranted(it.data))
        }
        return { launcher.launch(IntentSenderRequest.Builder((it as GoogleConsent).intent.intentSender).build()) }
    }
}

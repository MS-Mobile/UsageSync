package com.msmobile.usagesync

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.msmobile.usagesync.di.AndroidViewModels
import com.msmobile.usagesync.drive.GoogleAuthorization
import com.msmobile.usagesync.platform.AndroidPlatform
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var authorization: GoogleAuthorization
    private var openApps by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openApps = intent.getBooleanExtra(EXTRA_OPEN_APPS, false)
        val viewModels = EntryPointAccessors.fromApplication(this, AndroidViewModels::class.java)
        val platform = AndroidPlatform(this, authorization)
        setContent {
            Main(viewModels, platform, openApps = openApps, onAppsOpened = { openApps = false })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_APPS, false)) openApps = true
    }

    companion object {
        private const val EXTRA_OPEN_APPS = "openApps"

        /** Opens the app, or the list of apps on all devices when [openApps] is set. */
        fun intent(context: Context, openApps: Boolean): Intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_APPS, openApps)
    }
}

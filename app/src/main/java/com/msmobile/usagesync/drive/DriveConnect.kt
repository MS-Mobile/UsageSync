package com.msmobile.usagesync.drive

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.R
import com.msmobile.usagesync.drive.DriveConnectViewModel.UiEvent
import com.msmobile.usagesync.drive.DriveConnectViewModel.UiState

/** Returns the action that starts connecting Google Drive. Failures are shown to the user here. */
@Composable
fun rememberDriveConnect(
    onConnected: () -> Unit,
    viewModel: DriveConnectViewModel = hiltViewModel(),
): () -> Unit {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnConnected by rememberUpdatedState(onConnected)
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onEvent(UiEvent.ConsentFinished(it.data))
    }
    LaunchedEffect(uiState) {
        val state = uiState
        if (state == UiState.Idle) return@LaunchedEffect
        viewModel.onEvent(UiEvent.StateHandled)
        when (state) {
            UiState.Idle -> Unit
            is UiState.ShowConsent -> launcher.launch(IntentSenderRequest.Builder(state.intent.intentSender).build())
            UiState.Connected -> currentOnConnected()
            UiState.Failed -> Toast.makeText(context, R.string.drive_failed, Toast.LENGTH_LONG).show()
        }
    }
    return { viewModel.onEvent(UiEvent.ConnectClicked) }
}

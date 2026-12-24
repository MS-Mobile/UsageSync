package com.msmobile.usagesync.drive

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.sync.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** The Google consent flow, shared by every screen that can connect Drive. */
@HiltViewModel
class DriveConnectViewModel @Inject constructor(
    private val authorization: GoogleAuthorization,
    private val store: SessionStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.ConnectClicked -> onConnectClicked()
            is UiEvent.ConsentFinished -> onConsentFinished(event.data)
            UiEvent.StateHandled -> _uiState.value = UiState.Idle
        }
    }

    private fun onConnectClicked() {
        viewModelScope.launch {
            _uiState.value = try {
                authorization.consentRequest()?.let(UiState::ShowConsent) ?: connected()
            } catch (_: IOException) {
                UiState.Failed
            }
        }
    }

    private fun onConsentFinished(data: Intent?) {
        viewModelScope.launch {
            _uiState.value = if (authorization.isGranted(data)) connected() else UiState.Failed
        }
    }

    /** Saved before the first sync starts, so nothing asks to connect Drive while it runs. */
    private suspend fun connected(): UiState {
        store.updateState {
            if (it.syncStatus.isDriveConnected) it else it.copy(syncStatus = SyncStatus.FIRST_SYNC)
        }
        return UiState.Connected
    }

    // --- Nested types stay at the bottom of the file ---

    sealed class UiEvent {
        data object ConnectClicked : UiEvent()
        data class ConsentFinished(val data: Intent?) : UiEvent()
        data object StateHandled : UiEvent()
    }

    sealed class UiState {
        data object Idle : UiState()
        data class ShowConsent(val intent: PendingIntent) : UiState()
        data object Connected : UiState()
        data object Failed : UiState()
    }
}

package com.msmobile.usagesync.drive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.sync.SyncStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** The Google consent flow, shared by every screen that can connect Drive. */
class DriveConnectViewModel @Inject constructor(
    private val signIn: DriveSignIn,
    private val store: SessionStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState
    private var connecting: Job? = null

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.ConnectClicked -> onConnectClicked()
            is UiEvent.ConsentFinished -> onConsentFinished(event.isGranted)
            UiEvent.StateHandled -> _uiState.value = UiState.Idle
        }
    }

    /** Starts over when clicked again, because the user may have closed Google's page. */
    private fun onConnectClicked() {
        connecting?.cancel()
        connecting = viewModelScope.launch {
            _uiState.value = try {
                signIn.connect()?.let(UiState::ShowConsent) ?: connected()
            } catch (_: IOException) {
                UiState.Failed
            }
        }
    }

    private fun onConsentFinished(isGranted: Boolean) {
        viewModelScope.launch {
            _uiState.value = if (isGranted) connected() else UiState.Failed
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
        data class ConsentFinished(val isGranted: Boolean) : UiEvent()
        data object StateHandled : UiEvent()
    }

    sealed class UiState {
        data object Idle : UiState()
        data class ShowConsent(val consent: Consent) : UiState()
        data object Connected : UiState()
        data object Failed : UiState()
    }
}

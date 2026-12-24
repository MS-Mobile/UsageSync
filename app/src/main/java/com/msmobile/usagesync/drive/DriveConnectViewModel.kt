package com.msmobile.usagesync.drive

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
) : ViewModel() {
    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.ConnectClicked -> onConnectClicked()
            is UiEvent.ConsentFinished ->
                _uiState.value = if (authorization.isGranted(event.data)) UiState.Connected else UiState.Failed
            UiEvent.StateHandled -> _uiState.value = UiState.Idle
        }
    }

    private fun onConnectClicked() {
        viewModelScope.launch {
            _uiState.value = try {
                authorization.consentRequest()?.let(UiState::ShowConsent) ?: UiState.Connected
            } catch (_: IOException) {
                UiState.Failed
            }
        }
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

package com.msmobile.usagesync.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val refresher: Refresher,
    private val totals: TotalsRepository,
    private val mapper: TodayUiStateMapper,
    private val dateTimeProvider: DateTimeProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        viewModelScope.launch {
            totals.today.filterNotNull().collect { summary ->
                _uiState.update { it.copy(today = mapper.map(summary, dateTimeProvider.zoneId())) }
            }
        }
    }

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.Resumed, UiEvent.SyncClicked, UiEvent.DriveConnected -> refresh()
        }
    }

    private fun refresh() {
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            try {
                refresher.refresh()
            } finally {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    // --- Nested types stay at the bottom of the file ---

    sealed class UiEvent {
        data object Resumed : UiEvent()
        data object SyncClicked : UiEvent()
        data object DriveConnected : UiEvent()
    }

    data class UiState(val today: TodayUiState? = null, val isSyncing: Boolean = false)
}

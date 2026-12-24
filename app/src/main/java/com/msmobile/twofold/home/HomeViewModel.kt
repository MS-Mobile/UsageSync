package com.msmobile.twofold.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.twofold.R
import com.msmobile.twofold.util.DateTimeProvider
import com.msmobile.twofold.util.DispatcherProvider
import com.msmobile.twofold.util.StringResource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dateTimeProvider: DateTimeProvider,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.ViewCreated -> onViewCreated()
        }
    }

    private fun onViewCreated() {
        _uiState.update { it.copy(eventState = UiEventState.Loading) }
        viewModelScope.launch {
            val today = withContext(dispatcherProvider.io) { dateTimeProvider.nowLocalDate() }
            _uiState.update {
                it.copy(
                    title = StringResource(R.string.home_title, listOf(today.toString())),
                    eventState = UiEventState.Idle,
                )
            }
        }
    }

    // --- Nested types stay at the bottom of the file ---

    sealed class UiEvent {
        data object ViewCreated : UiEvent()
    }

    sealed class UiEventState {
        data object Idle : UiEventState()
        data object Loading : UiEventState()
    }

    data class UiState(
        val title: StringResource? = null,
        val eventState: UiEventState = UiEventState.Idle,
    )
}

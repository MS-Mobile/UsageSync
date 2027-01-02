package com.msmobile.usagesync.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.refresh.RefreshScheduler
import com.msmobile.usagesync.storage.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

class OnboardingViewModel @Inject constructor(
    private val checks: DeviceChecks,
    private val store: SessionStore,
    private val scheduler: RefreshScheduler,
) : ViewModel() {
    private val steps = if (checks.needsSetup) Step.entries else listOf(Step.WELCOME, Step.DRIVE, Step.WIDGET)
    private val _uiState = MutableStateFlow(UiState(steps = steps))
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.Resumed -> onResumed()
            UiEvent.NextClicked -> onNext()
            UiEvent.BackClicked -> onBack()
            UiEvent.DriveConnected -> onDriveConnected()
            UiEvent.AutostartOpened -> onAutostartOpened()
            UiEvent.Finished -> onFinished()
        }
    }

    private fun onResumed() {
        _uiState.update {
            it.copy(
                isBatteryUnrestricted = checks.isBatteryUnrestricted(),
                showAutostart = checks.hasAutostartSetting(),
            )
        }
        // Coming back from Settings with access granted: nothing is left to do on this step.
        if (_uiState.value.step == Step.USAGE && checks.hasUsageAccess()) onNext()
    }

    private fun onNext() = moveToFirst(steps.dropWhile { it <= _uiState.value.step })

    private fun onBack() = moveToFirst(steps.takeWhile { it < _uiState.value.step }.asReversed())

    /** The usage step has nothing to do once access is granted. Without candidates the step stays. */
    private fun moveToFirst(candidates: List<Step>) {
        val step = candidates.firstOrNull { it != Step.USAGE || !checks.hasUsageAccess() } ?: return
        _uiState.update { it.copy(step = step) }
    }

    private fun onDriveConnected() {
        scheduler.refreshNow()
        onNext()
    }

    private fun onAutostartOpened() {
        _uiState.update { it.copy(isAutostartOpened = true) }
        viewModelScope.launch { store.updateState { it.copy(autostartOpened = true) } }
    }

    private fun onFinished() {
        viewModelScope.launch {
            store.updateState { it.copy(onboardingDone = true) }
            _uiState.update { it.copy(eventState = UiEventState.Finished) }
        }
    }

    // --- Nested types stay at the bottom of the file ---

    enum class Step { WELCOME, USAGE, DRIVE, BACKGROUND, WIDGET }

    sealed class UiEvent {
        data object Resumed : UiEvent()
        data object NextClicked : UiEvent()
        data object BackClicked : UiEvent()
        data object DriveConnected : UiEvent()
        data object AutostartOpened : UiEvent()
        data object Finished : UiEvent()
    }

    sealed class UiEventState {
        data object Idle : UiEventState()
        data object Finished : UiEventState()
    }

    data class UiState(
        val step: Step = Step.WELCOME,
        val steps: List<Step> = Step.entries,
        val isBatteryUnrestricted: Boolean = false,
        val showAutostart: Boolean = false,
        val isAutostartOpened: Boolean = false,
        val eventState: UiEventState = UiEventState.Idle,
    )
}

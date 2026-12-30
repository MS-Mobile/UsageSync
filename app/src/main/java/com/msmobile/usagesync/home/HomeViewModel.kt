package com.msmobile.usagesync.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TodaySummary
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
    private val checks: DeviceChecks,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            totals.today.filterNotNull().collect { summary ->
                val today = mapper.map(summary, dateTimeProvider.zoneId())
                _uiState.update { it.copy(today = today, selected = it.selected?.updatedFrom(today)) }
            }
        }
    }

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.Resumed -> onResumed()
            UiEvent.DriveConnected -> refresh()
            is UiEvent.TimelineTapped -> onTimelineTapped(event.deviceId, event.position)
            UiEvent.PreviousSlice -> moveSelection(-1)
            UiEvent.NextSlice -> moveSelection(1)
        }
    }

    /** Shows what the last background update stored. Checking again should not bring new numbers. */
    private fun onResumed() {
        viewModelScope.launch {
            val lackedAccess = totals.today.value?.hasUsageAccess == false
            totals.reload()
            val summary = totals.today.value ?: return@launch
            val gotAccess = lackedAccess && summary.hasUsageAccess
            val hasStalled = summary.hasUsageAccess && !gotAccess && summary.age() > STALLED_AFTER
            val isRestricted = !checks.isBatteryUnrestricted()
            // Stays until fixed: the refresh below would otherwise hide it at once.
            _uiState.update { it.copy(isBackgroundBlocked = isRestricted && (hasStalled || it.isBackgroundBlocked)) }
            if (gotAccess || needsRefresh(summary)) refresh()
        }
    }

    /** Picks the nearest slice, because many are too thin to hit. */
    private fun onTimelineTapped(deviceId: String, position: Float) {
        val slices = _uiState.value.today?.slices(deviceId).orEmpty()
        // Split screen can put two apps at the same place; the later one is drawn on top.
        val nearest = slices.asReversed().minByOrNull { it.span.distanceTo(position) } ?: return
        _uiState.update { it.copy(selected = SelectedSlice(deviceId, nearest)) }
    }

    private fun moveSelection(by: Int) = _uiState.update { state ->
        val selected = state.selected ?: return@update state
        val slices = state.today?.slices(selected.deviceId).orEmpty()
        val slice = slices.getOrNull(slices.indexOf(selected.slice) + by) ?: return@update state
        state.copy(selected = selected.copy(slice = slice))
    }

    /** The same slice in newer numbers, where it may have grown, or null when it is gone. */
    private fun SelectedSlice.updatedFrom(today: TodayUiState): SelectedSlice? =
        today.slices(deviceId).find { it.startedAt == slice.startedAt && it.name == slice.name }?.let { copy(slice = it) }

    private fun TodayUiState.slices(deviceId: String): List<TodayUiState.Slice> =
        timeline?.lanes?.find { it.deviceId == deviceId }?.slices.orEmpty()

    private fun TodayUiState.Span.distanceTo(position: Float): Float =
        maxOf(start - position, position - (start + width), 0f)

    private fun needsRefresh(summary: TodaySummary): Boolean {
        val collectedAt = summary.devices.first().device.updatedAt
        val isFirstToday = collectedAt < summary.dayStart
        val mayBeFixed = summary.syncStatus == SyncStatus.DRIVE_FULL || summary.syncStatus == SyncStatus.UPDATE_REQUIRED
        return isFirstToday || mayBeFixed || summary.calculatedAt - collectedAt > REFRESH_AFTER
    }

    /** Time since this device's usage was last collected, or 0 when it never was. */
    private fun TodaySummary.age(): Long {
        val collectedAt = devices.first().device.updatedAt
        return if (collectedAt == 0L) 0 else calculatedAt - collectedAt
    }

    private fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch { refresher.refresh() }
    }

    // --- Nested types stay at the bottom of the file ---

    sealed class UiEvent {
        data object Resumed : UiEvent()
        data object DriveConnected : UiEvent()

        /** [position] is a fraction of the timeline, from 0 to 1. */
        data class TimelineTapped(val deviceId: String, val position: Float) : UiEvent()
        data object PreviousSlice : UiEvent()
        data object NextSlice : UiEvent()
    }

    /** [isBackgroundBlocked] is set when updates stalled and Android's battery settings can explain it. */
    data class UiState(
        val today: TodayUiState? = null,
        val isBackgroundBlocked: Boolean = false,
        val selected: SelectedSlice? = null,
    )

    data class SelectedSlice(val deviceId: String, val slice: TodayUiState.Slice)

    private companion object {
        const val HOUR = 60 * 60_000L
        const val REFRESH_AFTER = HOUR
        const val STALLED_AFTER = 12 * HOUR
    }
}

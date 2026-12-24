package com.msmobile.usagesync.apps

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.today.durationText
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = DeviceAppsViewModel.Factory::class)
class DeviceAppsViewModel @AssistedInject constructor(
    @Assisted private val deviceId: String,
    private val totals: TotalsRepository,
    private val appUsage: AppUsageRepository,
    private val mapper: TodayUiStateMapper,
    private val dateTimeProvider: DateTimeProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        viewModelScope.launch {
            // Android can restore this screen without Home having loaded the totals first.
            if (totals.today.value == null) totals.reload()
            totals.today.filterNotNull().collectLatest { summary ->
                val device = mapper.map(summary, dateTimeProvider.zoneId()).devices.find { it.id == deviceId }
                _uiState.value = UiState(device, rows(appUsage.today(deviceId)))
            }
        }
    }

    private fun rows(apps: List<AppUsage>): List<AppRow> {
        val longest = apps.maxOfOrNull { it.time }?.coerceAtLeast(1) ?: return emptyList()
        return apps.map {
            AppRow(
                app = it.app,
                name = it.name,
                icon = it.icon,
                time = if (it.time < MINUTE) "<1m" else durationText(it.time),
                share = it.time.toFloat() / longest,
            )
        }
    }

    // --- Nested types stay at the bottom of the file ---

    @AssistedFactory
    interface Factory {
        fun create(deviceId: String): DeviceAppsViewModel
    }

    /** [apps] is null until loaded. */
    data class UiState(val device: TodayUiState.DeviceRow? = null, val apps: List<AppRow>? = null)

    /** [share] compares the app with the most used one, from 0 to 1. */
    data class AppRow(val app: String, val name: String, val icon: ImageBitmap?, val time: String, val share: Float)

    private companion object {
        const val MINUTE = 60_000L
    }
}

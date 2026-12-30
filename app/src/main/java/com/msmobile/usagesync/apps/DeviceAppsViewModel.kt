package com.msmobile.usagesync.apps

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.today.appTimeText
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
    @Assisted private val deviceId: String?,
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
                val today = mapper.map(summary, dateTimeProvider.zoneId())
                _uiState.value = if (deviceId == null) {
                    UiState(combined = today.combined, apps = rows(appUsage.today(today.devices.map { it.id }), summary.topApps))
                } else {
                    UiState(today.devices.find { it.id == deviceId }, apps = rows(appUsage.today(listOf(deviceId)), summary.topApps))
                }
            }
        }
    }

    private fun rows(apps: List<AppUsage>, top: TopApps): List<AppRow> {
        val longest = apps.maxOfOrNull { it.time }?.coerceAtLeast(1) ?: return emptyList()
        return apps.map {
            AppRow(
                app = it.app,
                name = it.name,
                icon = it.icon,
                time = appTimeText(it.time),
                share = it.time.toFloat() / longest,
                rank = top.rankOf(it.app),
            )
        }
    }

    // --- Nested types stay at the bottom of the file ---

    @AssistedFactory
    interface Factory {
        fun create(deviceId: String?): DeviceAppsViewModel
    }

    /** Shows one [device], or all of them together when [combined] is set. [apps] is null until loaded. */
    data class UiState(
        val device: TodayUiState.DeviceRow? = null,
        val combined: String? = null,
        val apps: List<AppRow>? = null,
    )

    /** [share] compares the app with the most used one, from 0 to 1. [rank] is its place on all devices together. */
    data class AppRow(
        val app: String,
        val name: String,
        val icon: ImageBitmap?,
        val time: String,
        val share: Float,
        val rank: Int? = null,
    )
}

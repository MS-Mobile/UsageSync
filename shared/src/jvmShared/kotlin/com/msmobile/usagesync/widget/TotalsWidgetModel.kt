package com.msmobile.usagesync.widget

import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject

/** What every widget shows, and when it changes. */
class TotalsWidgetModel @Inject constructor(
    private val totals: TotalsRepository,
    private val mapper: TodayUiStateMapper,
    private val dateTimeProvider: DateTimeProvider,
    store: SessionStore,
) {
    val content: Flow<Content> = combine(totals.today.filterNotNull(), store.widgetOpacity) { summary, opacity ->
        Content(mapper.map(summary, dateTimeProvider.zoneId()), opacity)
    }

    suspend fun reload() = totals.reload()

    data class Content(val state: TodayUiState, val opacity: Int)
}

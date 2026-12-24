package com.msmobile.usagesync.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        // Scheduling again would cancel the running refresh and start over.
        if (!entryPoint.refresher().isRefreshing.value) entryPoint.refreshScheduler().refreshNow()
    }
}

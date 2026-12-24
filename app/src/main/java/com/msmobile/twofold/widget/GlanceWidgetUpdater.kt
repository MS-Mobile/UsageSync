package com.msmobile.twofold.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.msmobile.twofold.refresh.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class GlanceWidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) : WidgetUpdater {
    override suspend fun update() = TotalsWidget().updateAll(context)
}

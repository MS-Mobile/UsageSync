package com.msmobile.usagesync.widget

import androidx.glance.color.ColorProvider
import com.msmobile.usagesync.ui.theme.AlertDark
import com.msmobile.usagesync.ui.theme.AlertLight
import com.msmobile.usagesync.ui.theme.Ink
import com.msmobile.usagesync.ui.theme.InkMuted
import com.msmobile.usagesync.ui.theme.Mist
import com.msmobile.usagesync.ui.theme.MistDeep
import com.msmobile.usagesync.ui.theme.MistMuted
import com.msmobile.usagesync.ui.theme.NightCard
import com.msmobile.usagesync.ui.theme.NightDeep
import com.msmobile.usagesync.ui.theme.Snow

internal object WidgetColors {
    val background = ColorProvider(day = Snow, night = NightCard)
    val text = ColorProvider(day = Ink, night = Mist)
    val muted = ColorProvider(day = InkMuted, night = MistMuted)
    val button = ColorProvider(day = MistDeep, night = NightDeep)
    val alert = ColorProvider(day = AlertLight, night = AlertDark)
}

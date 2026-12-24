package com.msmobile.twofold.widget

import androidx.glance.color.ColorProvider
import com.msmobile.twofold.ui.theme.AlertDark
import com.msmobile.twofold.ui.theme.AlertLight
import com.msmobile.twofold.ui.theme.Ink
import com.msmobile.twofold.ui.theme.InkMuted
import com.msmobile.twofold.ui.theme.Mist
import com.msmobile.twofold.ui.theme.MistDeep
import com.msmobile.twofold.ui.theme.MistMuted
import com.msmobile.twofold.ui.theme.NightCard
import com.msmobile.twofold.ui.theme.NightDeep
import com.msmobile.twofold.ui.theme.Snow

internal object WidgetColors {
    val background = ColorProvider(day = Snow, night = NightCard)
    val text = ColorProvider(day = Ink, night = Mist)
    val muted = ColorProvider(day = InkMuted, night = MistMuted)
    val button = ColorProvider(day = MistDeep, night = NightDeep)
    val alert = ColorProvider(day = AlertLight, night = AlertDark)
}

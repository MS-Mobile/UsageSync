package com.msmobile.usagesync.widget

import androidx.compose.ui.graphics.Color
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
    val text = ColorProvider(day = Ink, night = Mist)
    val muted = ColorProvider(day = InkMuted, night = MistMuted)
    val alert = ColorProvider(day = AlertLight, night = AlertDark)

    /** [opacity] is in percent. It applies to backgrounds only: text, icons and bars stay solid. */
    fun background(opacity: Int) = ColorProvider(day = Snow.faded(opacity), night = NightCard.faded(opacity))

    fun button(opacity: Int) = ColorProvider(day = MistDeep.faded(opacity), night = NightDeep.faded(opacity))

    private fun Color.faded(opacity: Int) = copy(alpha = opacity / 100f)
}

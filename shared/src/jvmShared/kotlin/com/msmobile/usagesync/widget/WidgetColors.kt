package com.msmobile.usagesync.widget

import androidx.compose.ui.graphics.Color
import com.msmobile.usagesync.ui.theme.AlertDark
import com.msmobile.usagesync.ui.theme.AlertLight
import com.msmobile.usagesync.ui.theme.Ink
import com.msmobile.usagesync.ui.theme.InkMuted
import com.msmobile.usagesync.ui.theme.Mist
import com.msmobile.usagesync.ui.theme.MistMuted
import com.msmobile.usagesync.ui.theme.NightCard
import com.msmobile.usagesync.ui.theme.Snow

internal object WidgetColors {
    val text = WidgetColor(day = Ink, night = Mist)
    val muted = WidgetColor(day = InkMuted, night = MistMuted)
    val alert = WidgetColor(day = AlertLight, night = AlertDark)

    /** [opacity] is in percent. It applies to backgrounds only: text, icons and bars stay solid. */
    fun background(opacity: Int) = WidgetColor(day = Snow.faded(opacity), night = NightCard.faded(opacity))

    private fun Color.faded(opacity: Int) = copy(alpha = opacity / 100f)
}

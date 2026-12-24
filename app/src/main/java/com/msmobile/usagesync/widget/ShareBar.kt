package com.msmobile.usagesync.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.Ink
import com.msmobile.usagesync.ui.theme.Mist
import com.msmobile.usagesync.ui.theme.MistDeep
import com.msmobile.usagesync.ui.theme.NightDeep
import com.msmobile.usagesync.ui.theme.color

/** Draws how the combined time splits: this device alone, several at once, then the others. Glance has no weighted rows. */
internal object ShareBar {
    fun draw(context: Context, state: TodayUiState, widthPx: Int, heightPx: Int): Bitmap {
        val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isNight = nightMode == Configuration.UI_MODE_NIGHT_YES
        val bitmap = Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, width, height, height / 2, height / 2, Path.Direction.CW) })
        canvas.drawColor((if (isNight) NightDeep else MistDeep).toArgb())

        val paint = Paint()
        var x = 0f
        segments(state, both = if (isNight) Mist else Ink).forEach { (color, share) ->
            paint.color = color.toArgb()
            canvas.drawRect(x, 0f, x + share * width, height, paint)
            x += share * width
        }
        return bitmap
    }

    private fun segments(state: TodayUiState, both: Color): List<Pair<Color, Float>> {
        val devices = state.devices.map { it.accent.color to it.ownShare }
        return devices.take(1) + (both to state.sharedShare) + devices.drop(1)
    }
}

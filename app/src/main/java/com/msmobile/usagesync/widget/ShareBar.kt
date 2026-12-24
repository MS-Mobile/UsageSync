package com.msmobile.usagesync.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.toArgb
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.appColor

/** Draws how the time splits between apps. Glance has no weighted rows. */
internal object ShareBar {
    fun draw(apps: List<TodayUiState.AppShare>, widthPx: Int, heightPx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, width, height, height / 2, height / 2, Path.Direction.CW) })

        val gap = height / 5
        val paint = Paint()
        var x = 0f
        apps.forEachIndexed { index, app ->
            val end = x + app.share * width
            val isLast = index == apps.lastIndex
            paint.color = appColor(app.rank).toArgb()
            canvas.drawRect(x, 0f, if (isLast) width else maxOf(end - gap, x + 1), height, paint)
            x = end
        }
        return bitmap
    }
}

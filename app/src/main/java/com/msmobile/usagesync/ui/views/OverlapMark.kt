package com.msmobile.usagesync.ui.views

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import com.msmobile.usagesync.ui.theme.PhoneAmber
import com.msmobile.usagesync.ui.theme.TabletBlue

/** The app's symbol: a tablet and a phone, with the part they share drawn once. */
@Composable
fun OverlapMark(modifier: Modifier = Modifier) {
    val both = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.aspectRatio(WIDTH / HEIGHT)) {
        val unit = size.width / WIDTH
        fun screen(left: Float, top: Float, width: Float, height: Float, corner: Float) = Path().apply {
            val bounds = Rect(Offset(left * unit, top * unit), Size(width * unit, height * unit))
            addRoundRect(RoundRect(bounds, CornerRadius(corner * unit)))
        }
        val tablet = screen(0f, 0f, 160f, 200f, 24f)
        val phone = screen(120f, 40f, 100f, 160f, 22f)
        drawPath(tablet, TabletBlue)
        drawPath(phone, PhoneAmber)
        drawPath(Path.combine(PathOperation.Intersect, tablet, phone), both)
    }
}

private const val WIDTH = 220f
private const val HEIGHT = 200f

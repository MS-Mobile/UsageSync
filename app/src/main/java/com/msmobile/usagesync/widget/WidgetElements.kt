package com.msmobile.usagesync.widget

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.TextUnit
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import androidx.compose.foundation.Image as ComposeImage
import androidx.compose.foundation.layout.Box as ComposeBox
import androidx.compose.foundation.layout.Column as ComposeColumn
import androidx.compose.foundation.layout.Row as ComposeRow
import androidx.compose.foundation.layout.RowScope as ComposeRowScope
import androidx.compose.ui.Alignment as ComposeAlignment
import androidx.compose.ui.layout.ContentScale as ComposeContentScale
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontWeight as ComposeFontWeight
import androidx.glance.Image as GlanceImage
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Box as GlanceBox
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.ContentScale as GlanceContentScale
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.RowScope as GlanceRowScope
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.TextStyle as GlanceTextStyle

/*
 * The elements the widget is built from. On the home screen they are Glance's own. A Compose preview can't draw
 * those, so there each one is the Compose element that looks the same. Previews and screenshot tests therefore
 * check the widget's layout, but not how Glance and the launcher draw it.
 */

@Composable
internal fun WidgetColumn(
    modifier: WidgetModifier = WidgetModifier(),
    isCentered: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (LocalInspectionMode.current) {
        val arrangement = if (isCentered) Arrangement.Center else Arrangement.Top
        ComposeColumn(modifier.compose, verticalArrangement = arrangement) { content() }
    } else {
        val alignment = if (isCentered) GlanceAlignment.CenterVertically else GlanceAlignment.Top
        GlanceColumn(modifier.glance, verticalAlignment = alignment) { content() }
    }
}

/** Centers its content vertically. */
@Composable
internal fun WidgetRow(modifier: WidgetModifier = WidgetModifier(), content: @Composable WidgetRowScope.() -> Unit) {
    if (LocalInspectionMode.current) {
        ComposeRow(modifier.compose, verticalAlignment = ComposeAlignment.CenterVertically) {
            WidgetRowScope(compose = this).content()
        }
    } else {
        GlanceRow(modifier.glance, verticalAlignment = GlanceAlignment.CenterVertically) {
            WidgetRowScope(glance = this).content()
        }
    }
}

/** Holds the scope of whichever row is being drawn. */
internal class WidgetRowScope(private val glance: GlanceRowScope? = null, private val compose: ComposeRowScope? = null) {
    fun WidgetModifier.defaultWeight(): WidgetModifier {
        val modifier = this
        return WidgetModifier(
            glance = this@WidgetRowScope.glance?.run { modifier.glance.defaultWeight() } ?: modifier.glance,
            compose = this@WidgetRowScope.compose?.run { modifier.compose.weight(1f) } ?: modifier.compose,
        )
    }
}

@Composable
internal fun WidgetBox(modifier: WidgetModifier, content: @Composable () -> Unit = {}) {
    if (LocalInspectionMode.current) {
        ComposeBox(modifier.compose) { content() }
    } else {
        GlanceBox(modifier.glance, content = content)
    }
}

/** Stretches [bitmap] to fill its bounds. It is decoration, so screen readers skip it. */
@Composable
internal fun WidgetImage(bitmap: Bitmap, modifier: WidgetModifier) {
    if (LocalInspectionMode.current) {
        ComposeImage(bitmap.asImageBitmap(), null, modifier.compose, contentScale = ComposeContentScale.FillBounds)
    } else {
        GlanceImage(ImageProvider(bitmap), null, modifier.glance, contentScale = GlanceContentScale.FillBounds)
    }
}

/** A single line of text. */
@Composable
internal fun WidgetText(text: String, color: ColorProvider, fontSize: TextUnit, isBold: Boolean = false) {
    if (LocalInspectionMode.current) {
        val style = ComposeTextStyle(
            color = color.getColor(LocalContext.current),
            fontSize = fontSize,
            fontWeight = if (isBold) ComposeFontWeight.Bold else null,
        )
        BasicText(text, style = style, maxLines = 1)
    } else {
        val style = GlanceTextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = if (isBold) GlanceFontWeight.Bold else null,
        )
        Text(text, style = style, maxLines = 1)
    }
}

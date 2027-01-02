package com.msmobile.usagesync.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.msmobile.usagesync.MainActivity
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

object GlanceWidgetKit : WidgetKit {
    private val LocalRow = compositionLocalOf<RowScope?> { null }

    @Composable
    override fun Column(modifier: WidgetModifier, isCentered: Boolean, content: @Composable () -> Unit) =
        Column(modifier.glance(), if (isCentered) Alignment.CenterVertically else Alignment.Top) { content() }

    @Composable
    override fun Row(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Row(modifier.glance(), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalRow provides this, content = content)
        }

    @Composable
    override fun Box(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Box(modifier.glance(), content = content)

    @Composable
    override fun Text(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean) = Text(
        text = text,
        style = TextStyle(color.glance(), fontSize, if (isBold) FontWeight.Bold else null),
        maxLines = 1,
    )

    /** Glance can't draw, so this becomes a picture. */
    @Composable
    override fun Drawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit) {
        val density = Density(LocalContext.current)
        val (width, height) = with(density) { size.width.roundToPx().coerceAtLeast(1) to size.height.roundToPx().coerceAtLeast(1) }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(width.toFloat(), height.toFloat()), draw)
        Image(ImageProvider(bitmap), null, modifier.glance(), contentScale = ContentScale.FillBounds)
    }

    /** `stringResource` needs a Compose window, which a widget doesn't have. */
    @Composable
    override fun string(resource: StringResource, vararg arguments: Any): String =
        remember(resource, *arguments) { runBlocking { getString(resource, *arguments) } }

    private fun WidgetColor.glance() = ColorProvider(day, night)

    @Composable
    private fun WidgetModifier.glance(): GlanceModifier {
        val context = LocalContext.current
        val row = LocalRow.current
        var modifier: GlanceModifier = when (val width = width) {
            WidgetSize.Wrap -> GlanceModifier
            WidgetSize.Fill -> GlanceModifier.fillMaxWidth()
            WidgetSize.Share ->
                with(checkNotNull(row) { "Only an element of a row can share it" }) { GlanceModifier.defaultWeight() }
            is WidgetSize.Fixed -> GlanceModifier.width(width.size)
        }
        modifier = when (val height = height) {
            WidgetSize.Wrap, WidgetSize.Share -> modifier
            WidgetSize.Fill -> modifier.fillMaxHeight()
            is WidgetSize.Fixed -> modifier.height(height.size)
        }
        cornerRadius?.let { modifier = modifier.cornerRadius(it) }
        background?.let { modifier = modifier.background(it.glance()) }
        target?.let {
            modifier = modifier.clickable(actionStartActivity(MainActivity.intent(context, it == WidgetTarget.APPS)))
        }
        val horizontal = horizontalPadding ?: return modifier
        return modifier.padding(horizontal, verticalPadding ?: return modifier)
    }
}

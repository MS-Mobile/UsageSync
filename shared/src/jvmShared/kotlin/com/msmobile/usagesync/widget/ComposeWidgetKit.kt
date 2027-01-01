package com.msmobile.usagesync.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Does nothing in previews. */
val LocalWidgetClick = staticCompositionLocalOf<(WidgetTarget) -> Unit> { {} }

object ComposeWidgetKit : WidgetKit {
    private val LocalRow = compositionLocalOf<RowScope?> { null }

    @Composable
    override fun Column(modifier: WidgetModifier, isCentered: Boolean, content: @Composable () -> Unit) =
        Column(modifier.compose(), if (isCentered) Arrangement.Center else Arrangement.Top) { content() }

    @Composable
    override fun Row(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Row(modifier.compose(), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalRow provides this, content = content)
        }

    @Composable
    override fun Box(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Box(modifier.compose()) { content() }

    @Composable
    override fun Text(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean) = BasicText(
        text = text,
        style = TextStyle(color.now(), fontSize, if (isBold) FontWeight.Bold else null),
        maxLines = 1,
    )

    @Composable
    override fun Drawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit) =
        Canvas(modifier.compose(), draw)

    @Composable
    override fun string(resource: StringResource, vararg arguments: Any): String = stringResource(resource, *arguments)

    @Composable
    private fun WidgetColor.now(): Color = if (isSystemInDarkTheme()) night else day

    @Composable
    private fun WidgetModifier.compose(): Modifier {
        val click = LocalWidgetClick.current
        val row = LocalRow.current
        var modifier: Modifier = when (val width = width) {
            WidgetSize.Wrap -> Modifier
            WidgetSize.Fill -> Modifier.fillMaxWidth()
            WidgetSize.Share -> with(checkNotNull(row) { "Only an element of a row can share it" }) { Modifier.weight(1f) }
            is WidgetSize.Fixed -> Modifier.width(width.size)
        }
        modifier = when (val height = height) {
            WidgetSize.Wrap, WidgetSize.Share -> modifier
            WidgetSize.Fill -> modifier.fillMaxHeight()
            is WidgetSize.Fixed -> modifier.height(height.size)
        }
        cornerRadius?.let { modifier = modifier.clip(RoundedCornerShape(it)) }
        background?.let { modifier = modifier.background(it.now()) }
        target?.let { modifier = modifier.clickable { click(it) } }
        return modifier.padding(horizontalPadding ?: 0.dp, verticalPadding ?: 0.dp)
    }
}

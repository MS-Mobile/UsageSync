package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import org.jetbrains.compose.resources.StringResource

@Composable
internal fun WidgetColumn(
    modifier: WidgetModifier = WidgetModifier(),
    isCentered: Boolean = false,
    content: @Composable () -> Unit,
) = LocalWidgetKit.current.Column(modifier, isCentered, content)

@Composable
internal fun WidgetRow(modifier: WidgetModifier = WidgetModifier(), content: @Composable () -> Unit) =
    LocalWidgetKit.current.Row(modifier, content)

@Composable
internal fun WidgetBox(modifier: WidgetModifier, content: @Composable () -> Unit = {}) =
    LocalWidgetKit.current.Box(modifier, content)

@Composable
internal fun WidgetText(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean = false) =
    LocalWidgetKit.current.Text(text, color, fontSize, isBold)

@Composable
internal fun WidgetDrawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit) =
    LocalWidgetKit.current.Drawing(size, modifier, draw)

@Composable
internal fun widgetString(resource: StringResource, vararg arguments: Any): String =
    LocalWidgetKit.current.string(resource, *arguments)

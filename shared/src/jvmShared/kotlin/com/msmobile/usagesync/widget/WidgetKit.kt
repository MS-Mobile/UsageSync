package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import org.jetbrains.compose.resources.StringResource

/**
 * Draws the elements the widget is built from. Compose draws them on Windows, in previews and in screenshot tests.
 * Android's home screen accepts only Glance's own elements, so there `:app` provides another kit.
 */
interface WidgetKit {
    @Composable
    fun Column(modifier: WidgetModifier, isCentered: Boolean, content: @Composable () -> Unit)

    /** Centers its content vertically. */
    @Composable
    fun Row(modifier: WidgetModifier, content: @Composable () -> Unit)

    @Composable
    fun Box(modifier: WidgetModifier, content: @Composable () -> Unit)

    /** A single line. */
    @Composable
    fun Text(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean)

    /** Decoration, so screen readers skip it. */
    @Composable
    fun Drawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit)

    @Composable
    fun string(resource: StringResource, vararg arguments: Any): String
}

val LocalWidgetKit = staticCompositionLocalOf<WidgetKit> { ComposeWidgetKit }

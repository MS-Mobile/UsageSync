package com.msmobile.usagesync.widget

import androidx.compose.ui.unit.Dp

/** What an element looks like. Each [WidgetKit] applies it from the outside in: size, corners, background, click, padding. */
data class WidgetModifier(
    val width: WidgetSize = WidgetSize.Wrap,
    val height: WidgetSize = WidgetSize.Wrap,
    val cornerRadius: Dp? = null,
    val background: WidgetColor? = null,
    val target: WidgetTarget? = null,
    val horizontalPadding: Dp? = null,
    val verticalPadding: Dp? = null,
) {
    fun fillMaxSize() = copy(width = WidgetSize.Fill, height = WidgetSize.Fill)
    fun fillMaxWidth() = copy(width = WidgetSize.Fill)
    fun width(width: Dp) = copy(width = WidgetSize.Fixed(width))
    fun height(height: Dp) = copy(height = WidgetSize.Fixed(height))
    fun size(size: Dp) = copy(width = WidgetSize.Fixed(size), height = WidgetSize.Fixed(size))
    fun cornerRadius(radius: Dp) = copy(cornerRadius = radius)
    fun background(color: WidgetColor) = copy(background = color)
    fun opens(target: WidgetTarget) = copy(target = target)
    fun padding(horizontal: Dp, vertical: Dp) = copy(horizontalPadding = horizontal, verticalPadding = vertical)

    /** An equal share of what the other elements of the row leave free. */
    fun shareOfRow() = copy(width = WidgetSize.Share)
}

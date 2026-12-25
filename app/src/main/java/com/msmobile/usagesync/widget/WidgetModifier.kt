package com.msmobile.usagesync.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.unit.ColorProvider

/** Builds the Glance modifier and its Compose twin together, for the elements in WidgetElements.kt. */
internal class WidgetModifier(val glance: GlanceModifier = GlanceModifier, val compose: Modifier = Modifier) {
    fun fillMaxSize() = WidgetModifier(glance.fillMaxSize(), compose.fillMaxSize())

    fun fillMaxWidth() = WidgetModifier(glance.fillMaxWidth(), compose.fillMaxWidth())

    fun width(width: Dp) = WidgetModifier(glance.width(width), compose.width(width))

    fun height(height: Dp) = WidgetModifier(glance.height(height), compose.height(height))

    fun size(size: Dp) = WidgetModifier(glance.size(size), compose.size(size))

    fun padding(horizontal: Dp, vertical: Dp) =
        WidgetModifier(glance.padding(horizontal, vertical), compose.padding(horizontal, vertical))

    /** Goes before [background]: Compose only rounds what comes after it. */
    fun cornerRadius(radius: Dp) =
        WidgetModifier(glance.cornerRadius(radius), compose.clip(RoundedCornerShape(radius)))

    @Composable
    fun background(color: ColorProvider) =
        WidgetModifier(glance.background(color), compose.background(color.getColor(LocalContext.current)))

    /** Marks the widget's outermost element. Previews have no use for it, nor for clicks. */
    fun appWidgetBackground() = WidgetModifier(glance.appWidgetBackground(), compose)

    fun clickable(action: Action) = WidgetModifier(glance.clickable(action), compose)
}

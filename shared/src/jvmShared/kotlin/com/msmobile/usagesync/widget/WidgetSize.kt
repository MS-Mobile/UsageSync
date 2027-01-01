package com.msmobile.usagesync.widget

import androidx.compose.ui.unit.Dp

sealed interface WidgetSize {
    data object Wrap : WidgetSize
    data object Fill : WidgetSize

    /** Only for the width of an element in a row. */
    data object Share : WidgetSize
    data class Fixed(val size: Dp) : WidgetSize
}

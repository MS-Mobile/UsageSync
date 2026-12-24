package com.msmobile.usagesync.refresh

fun interface WidgetUpdater {
    suspend fun update()
}

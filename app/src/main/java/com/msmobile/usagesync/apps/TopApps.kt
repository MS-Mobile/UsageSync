package com.msmobile.usagesync.apps

/** The most used apps in order, and the time with any other app in use. */
data class TopApps(val apps: List<AppTime> = emptyList(), val otherTime: Long = 0) {
    data class AppTime(val name: String, val time: Long)
}

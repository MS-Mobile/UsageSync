package com.msmobile.usagesync.apps

/** The most used apps in order, and the time with any other app in use. */
data class TopApps(val apps: List<AppTime> = emptyList(), val otherTime: Long = 0) {
    /** [ids] are all the IDs of the same app, which can be another one on each device. */
    data class AppTime(val app: String, val name: String, val time: Long, val ids: Set<String> = setOf(app))

    /** Position of [app] among the top ones, starting at 0, or null when it is not one of them. */
    fun rankOf(app: String): Int? = apps.indexOfFirst { app in it.ids }.takeIf { it >= 0 }
}

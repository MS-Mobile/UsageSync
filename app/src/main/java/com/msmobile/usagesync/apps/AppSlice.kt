package com.msmobile.usagesync.apps

import com.msmobile.usagesync.totals.Interval

/** One uninterrupted period in one app. */
data class AppSlice(val app: String, val name: String, val interval: Interval)

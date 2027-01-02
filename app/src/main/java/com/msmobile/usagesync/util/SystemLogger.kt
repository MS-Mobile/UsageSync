package com.msmobile.usagesync.util

import android.util.Log
import javax.inject.Inject

class SystemLogger @Inject constructor() : Logger {
    override fun log(message: String, cause: Throwable?) {
        Log.w("UsageSync", message, cause)
    }
}

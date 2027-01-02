package com.msmobile.usagesync.util

fun interface Logger {
    fun log(message: String, cause: Throwable?)
}

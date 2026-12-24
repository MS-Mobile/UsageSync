package com.msmobile.usagesync.navigation

/** Leaves the top screen. The first one stays: a second tap during the transition would empty the stack and crash. */
fun MutableList<*>.goBack() {
    if (size > 1) removeAt(lastIndex)
}

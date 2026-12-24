package com.msmobile.usagesync.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class GoBackTest {
    @Test
    fun `going back twice from the second screen keeps the first`() {
        val backStack = mutableListOf(AppDestination.Home, AppDestination.Settings)
        backStack.goBack()
        backStack.goBack()
        assertEquals(listOf(AppDestination.Home), backStack)
    }
}

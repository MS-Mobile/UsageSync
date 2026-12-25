package com.msmobile.usagesync

import com.msmobile.usagesync.navigation.AppDestination
import com.msmobile.usagesync.storage.AppState
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.util.MainDispatcherRule
import com.msmobile.usagesync.util.MockReferenceHolder
import com.msmobile.usagesync.widget.WidgetPreviewPublisher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `opens onboarding until it is done`() {
        assertEquals(AppDestination.Onboarding, createViewModel(onboardingDone = false).start.value)
        assertEquals(AppDestination.Home, createViewModel(onboardingDone = true).start.value)
    }

    @Test
    fun `leaving the app publishes the widget preview`() {
        val previewRef = MockReferenceHolder<WidgetPreviewPublisher>()
        createViewModel(previewRef = previewRef).onAppLeft()
        verifyBlocking(requireNotNull(previewRef.value)) { publish() }
    }

    private fun createViewModel(
        onboardingDone: Boolean = true,
        previewRef: MockReferenceHolder<WidgetPreviewPublisher>? = null,
    ): MainViewModel {
        val store = mock<SessionStore> { on { state() } doReturn AppState(onboardingDone = onboardingDone) }
        val preview = mock<WidgetPreviewPublisher>()
        previewRef?.value = preview
        return MainViewModel(store, preview)
    }
}

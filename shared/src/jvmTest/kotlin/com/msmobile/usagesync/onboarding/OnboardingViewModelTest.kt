package com.msmobile.usagesync.onboarding

import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.onboarding.OnboardingViewModel.Step
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiEvent
import com.msmobile.usagesync.refresh.RefreshScheduler
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.util.MainDispatcherRule
import com.msmobile.usagesync.util.MockReferenceHolder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doReturnConsecutively
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking

class OnboardingViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `returning from Settings with access moves on by itself`() {
        // Asked once when leaving the welcome step, then again after returning.
        val viewModel = createViewModel(usageAccess = listOf(false, true))
        viewModel.onEvent(UiEvent.NextClicked)
        assertEquals(Step.USAGE, viewModel.uiState.value.step)
        viewModel.onEvent(UiEvent.Resumed)
        assertEquals(Step.DRIVE, viewModel.uiState.value.step)
    }

    @Test
    fun `returning without access stays on the step`() {
        val viewModel = createViewModel(usageAccess = listOf(false))
        viewModel.onEvent(UiEvent.NextClicked)
        viewModel.onEvent(UiEvent.Resumed)
        assertEquals(Step.USAGE, viewModel.uiState.value.step)
    }

    @Test
    fun `usage step is skipped both ways when access exists`() {
        val viewModel = createViewModel(usageAccess = listOf(true))
        viewModel.onEvent(UiEvent.NextClicked)
        assertEquals(Step.DRIVE, viewModel.uiState.value.step)
        viewModel.onEvent(UiEvent.BackClicked)
        assertEquals(Step.WELCOME, viewModel.uiState.value.step)
    }

    @Test
    fun `onEvent with NextClicked goes straight to the widget when nothing needs setup`() {
        val viewModel = createViewModel(usageAccess = listOf(true), needsSetup = false)
        val visited = List(3) {
            viewModel.uiState.value.step.also { viewModel.onEvent(UiEvent.NextClicked) }
        }
        assertEquals(listOf(Step.WELCOME, Step.DRIVE, Step.WIDGET), visited)
    }

    @Test
    fun `connecting Drive syncs and moves on`() {
        val schedulerRef = MockReferenceHolder<RefreshScheduler>()
        val viewModel = createViewModel(usageAccess = listOf(true), schedulerRef = schedulerRef)
        viewModel.onEvent(UiEvent.NextClicked)
        viewModel.onEvent(UiEvent.DriveConnected)
        assertEquals(Step.BACKGROUND, viewModel.uiState.value.step)
        verify(requireNotNull(schedulerRef.value)).refreshNow()
    }

    @Test
    fun `finishing is remembered`() {
        val storeRef = MockReferenceHolder<SessionStore>()
        val viewModel = createViewModel(storeRef = storeRef)
        viewModel.onEvent(UiEvent.Finished)
        verifyBlocking(requireNotNull(storeRef.value)) { updateState(any()) }
        assertEquals(OnboardingViewModel.UiEventState.Finished, viewModel.uiState.value.eventState)
    }

    private fun createViewModel(
        usageAccess: List<Boolean> = listOf(false),
        needsSetup: Boolean = true,
        schedulerRef: MockReferenceHolder<RefreshScheduler>? = null,
        storeRef: MockReferenceHolder<SessionStore>? = null,
    ): OnboardingViewModel {
        val checks = mock<DeviceChecks> {
            on { hasUsageAccess() } doReturnConsecutively usageAccess
            on { this.needsSetup } doReturn needsSetup
        }
        val scheduler = mock<RefreshScheduler>()
        val store = mock<SessionStore>()
        schedulerRef?.value = scheduler
        storeRef?.value = store
        return OnboardingViewModel(checks, store, scheduler)
    }
}

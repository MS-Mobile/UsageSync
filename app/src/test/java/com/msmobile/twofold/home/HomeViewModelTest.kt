package com.msmobile.twofold.home

import com.msmobile.twofold.R
import com.msmobile.twofold.util.DateTimeProvider
import com.msmobile.twofold.util.DispatcherProvider
import com.msmobile.twofold.util.MainDispatcherRule
import com.msmobile.twofold.util.MockReferenceHolder
import com.msmobile.twofold.util.StringResource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import java.time.LocalDate

class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `onEvent with ViewCreated shows today's date in the title`() {
        val viewModel = createViewModel(today = LocalDate.of(2026, 1, 1))

        viewModel.onEvent(HomeViewModel.UiEvent.ViewCreated)

        assertEquals(
            StringResource(R.string.home_title, listOf("2026-01-01")),
            viewModel.uiState.value.title,
        )
        assertEquals(HomeViewModel.UiEventState.Idle, viewModel.uiState.value.eventState)
    }

    @Test
    fun `onEvent with ViewCreated reads the date from DateTimeProvider`() {
        val dateTimeProviderRef = MockReferenceHolder<DateTimeProvider>()
        val viewModel = createViewModel(dateTimeProviderRef = dateTimeProviderRef)

        viewModel.onEvent(HomeViewModel.UiEvent.ViewCreated)

        verify(requireNotNull(dateTimeProviderRef.value)).nowLocalDate()
    }

    // All mocks are created and stubbed here; tests steer them through parameters.
    private fun createViewModel(
        today: LocalDate = LocalDate.of(2026, 1, 1),
        dateTimeProviderRef: MockReferenceHolder<DateTimeProvider>? = null,
    ): HomeViewModel {
        val dateTimeProvider = mock<DateTimeProvider> {
            on { nowLocalDate() } doReturn today
        }
        dateTimeProviderRef?.value = dateTimeProvider
        return HomeViewModel(
            dateTimeProvider = dateTimeProvider,
            dispatcherProvider = DispatcherProvider(
                io = mainDispatcherRule.dispatcher,
                main = mainDispatcherRule.dispatcher,
            ),
        )
    }
}

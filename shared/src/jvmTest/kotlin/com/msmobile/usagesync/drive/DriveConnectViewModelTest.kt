package com.msmobile.usagesync.drive

import com.msmobile.usagesync.drive.DriveConnectViewModel.UiEvent
import com.msmobile.usagesync.drive.DriveConnectViewModel.UiState
import com.msmobile.usagesync.storage.testStore
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.util.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock

class DriveConnectViewModelTest {
    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private val store = testStore()

    @Test
    fun `granting access marks the first sync as pending`() = checkConsent(SyncStatus.NEVER, true, SyncStatus.FIRST_SYNC)

    @Test
    fun `signing in again marks the first sync as pending`() =
        checkConsent(SyncStatus.NEEDS_SIGN_IN, true, SyncStatus.FIRST_SYNC)

    @Test
    fun `connecting again keeps the last result`() = checkConsent(SyncStatus.OK, true, SyncStatus.OK)

    @Test
    fun `refusing access changes nothing`() = checkConsent(SyncStatus.NEVER, false, SyncStatus.NEVER)

    private fun checkConsent(before: SyncStatus, isGranted: Boolean, after: SyncStatus) = runBlocking {
        store.updateState { it.copy(syncStatus = before) }
        val viewModel = DriveConnectViewModel(signIn = mock(), store)
        viewModel.onEvent(UiEvent.ConsentFinished(isGranted))
        assertEquals(if (isGranted) UiState.Connected else UiState.Failed, viewModel.uiState.first { it != UiState.Idle })
        assertEquals(after, store.state().syncStatus)
    }
}

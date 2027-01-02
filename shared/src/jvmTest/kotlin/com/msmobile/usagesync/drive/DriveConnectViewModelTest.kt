package com.msmobile.usagesync.drive

import com.msmobile.usagesync.drive.DriveConnectViewModel.UiEvent
import com.msmobile.usagesync.drive.DriveConnectViewModel.UiState
import com.msmobile.usagesync.storage.testStore
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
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

    @Test
    fun `connecting again abandons the earlier attempt`() = runBlocking {
        val attempts = mutableListOf<CompletableDeferred<Consent?>>()
        val signIn = object : DriveSignIn {
            override suspend fun connect() = CompletableDeferred<Consent?>(currentCoroutineContext().job).also(attempts::add).await()
        }
        val viewModel = DriveConnectViewModel(signIn, store)
        viewModel.onEvent(UiEvent.ConnectClicked)
        viewModel.onEvent(UiEvent.ConnectClicked)

        assertEquals(listOf(true, false), attempts.map { it.isCancelled })
        attempts.last().complete(null)
        assertEquals(UiState.Connected, viewModel.uiState.first { it != UiState.Idle })
    }

    private fun checkConsent(before: SyncStatus, isGranted: Boolean, after: SyncStatus) = runBlocking {
        store.updateState { it.copy(syncStatus = before) }
        val viewModel = DriveConnectViewModel(signIn = mock(), store)
        viewModel.onEvent(UiEvent.ConsentFinished(isGranted))
        assertEquals(if (isGranted) UiState.Connected else UiState.Failed, viewModel.uiState.first { it != UiState.Idle })
        assertEquals(after, store.state().syncStatus)
    }
}

package com.msmobile.twofold.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.twofold.ui.theme.PreviewPhone
import com.msmobile.twofold.ui.theme.TwofoldTheme
import com.msmobile.twofold.util.resolve

/** Public entry point: wires the ViewModel. Referenced from the NavDisplay entry provider only. */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.onEvent(HomeViewModel.UiEvent.ViewCreated) }
    HomeScreenContent(uiState = uiState, onEvent = viewModel::onEvent)
}

/** Stateless UI: renders [uiState], reports user actions through [onEvent]. */
@Composable
private fun HomeScreenContent(
    uiState: HomeViewModel.UiState,
    onEvent: (HomeViewModel.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                uiState.eventState is HomeViewModel.UiEventState.Loading -> CircularProgressIndicator()
                uiState.title != null -> Text(
                    text = uiState.title.resolve(),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }
    }
}

@PreviewPhone
@Composable
internal fun HomeScreenPreview(
    @PreviewParameter(HomePreviewConfigProvider::class) config: HomePreviewConfig,
) {
    TwofoldTheme {
        HomeScreenContent(uiState = config.uiState, onEvent = {})
    }
}

package com.msmobile.usagesync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.navigation.AppDestination
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.widget.WidgetPreviewPublisher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    store: SessionStore,
    private val widgetPreview: WidgetPreviewPublisher,
) : ViewModel() {
    private val _start = MutableStateFlow<AppDestination?>(null)

    /** The screen that opens first. Null until that is known. */
    val start: StateFlow<AppDestination?> = _start

    init {
        viewModelScope.launch {
            _start.value = if (store.state().onboardingDone) AppDestination.Home else AppDestination.Onboarding
        }
    }

    /**
     * Publishes on the way out, just before the widget picker can be opened. On the first launch WorkManager
     * enables a component, which makes Android drop a preview published when the app opened.
     */
    fun onAppLeft() {
        viewModelScope.launch { widgetPreview.publish() }
    }
}

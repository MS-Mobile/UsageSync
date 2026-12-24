package com.msmobile.usagesync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.navigation.AppDestination
import com.msmobile.usagesync.storage.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Decides which screen opens first. Null until that is known. */
@HiltViewModel
class MainViewModel @Inject constructor(store: SessionStore) : ViewModel() {
    private val _start = MutableStateFlow<AppDestination?>(null)
    val start: StateFlow<AppDestination?> = _start

    init {
        viewModelScope.launch {
            _start.value = if (store.state().onboardingDone) AppDestination.Home else AppDestination.Onboarding
        }
    }
}

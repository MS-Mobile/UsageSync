package com.msmobile.usagesync.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Android starts the background updates by itself. Xiaomi's own autostart setting can only be changed on its page. */
class SystemAutoStart @Inject constructor() : AutoStart {
    override val isEnabled: StateFlow<Boolean?> = MutableStateFlow(null)

    override fun setEnabled(isEnabled: Boolean) = Unit
}

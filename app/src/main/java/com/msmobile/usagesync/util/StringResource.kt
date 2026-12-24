package com.msmobile.usagesync.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * A UI string as data: ViewModels put it in `UiState` so they never resolve text themselves.
 * Composables call [resolve].
 */
data class StringResource(
    @param:StringRes val textResId: Int,
    val arguments: List<Any> = emptyList(),
)

@Composable
fun StringResource.resolve(): String = stringResource(textResId, *arguments.toTypedArray())

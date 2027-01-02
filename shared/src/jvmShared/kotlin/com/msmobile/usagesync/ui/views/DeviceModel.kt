package com.msmobile.usagesync.ui.views

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/** A detail next to the name of a device, which is what the user recognizes it by. */
@Composable
fun DeviceModel(model: String, modifier: Modifier = Modifier) = Text(
    model,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
)

package com.msmobile.usagesync.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.done
import com.msmobile.usagesync.ui.theme.Snow
import com.msmobile.usagesync.ui.theme.TabletBlue
import org.jetbrains.compose.resources.stringResource

/** One setting: a check mark once [isDone], otherwise a button that leads to it. [progress] replaces both. */
@Composable
fun SettingCard(
    title: String,
    text: String?,
    isDone: Boolean,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    progress: String? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                text?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when {
                progress != null -> ProgressLabel(progress, Modifier.heightIn(min = 48.dp))
                isDone -> DoneMark()
                else -> SmallButton(action, onAction)
            }
        }
    }
}

@Composable
private fun DoneMark() {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = stringResource(Res.string.done),
            tint = Snow,
            modifier = Modifier.background(TabletBlue, CircleShape).padding(5.dp).size(18.dp),
        )
    }
}

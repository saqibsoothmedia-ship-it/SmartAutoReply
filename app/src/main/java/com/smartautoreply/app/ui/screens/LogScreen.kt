package com.smartautoreply.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartautoreply.app.R
import com.smartautoreply.app.data.db.ReplyOutcome
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.service.WhatsAppNotificationParser
import com.smartautoreply.app.ui.MainViewModel
import com.smartautoreply.app.ui.TimeFormat
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.theme.WaGreen

@Composable
fun LogScreen(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val entries by vm.log.collectAsStateWithLifecycle()
    AppScaffold(
        title = stringResource(R.string.activity_log),
        onBack = onBack,
        actions = {
            if (entries.isNotEmpty()) IconButton(onClick = { vm.clearLog() }) { Icon(Icons.Filled.DeleteSweep, stringResource(R.string.clear_log)) }
        },
    ) { padding ->
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.log_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@AppScaffold
        }
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp)) {
            items(entries, key = { it.id }) { e ->
                val outcome = runCatching { ReplyOutcome.valueOf(e.outcome) }.getOrNull()
                val mode = ModeType.fromName(e.modeType)
                val app = if (e.packageName == WhatsAppNotificationParser.WHATSAPP_BUSINESS) "WA Business" else "WhatsApp"
                ListItem(
                    leadingContent = { Text(mode?.emoji ?: "•", style = MaterialTheme.typography.titleLarge) },
                    headlineContent = { Text(e.sender) },
                    supportingContent = {
                        Text(
                            "${outcomeLabel(outcome)} · $app" + if (e.detail.isNotBlank() && outcome == ReplyOutcome.FAILED) "\n${e.detail}" else "",
                            color = when (outcome) {
                                ReplyOutcome.REPLIED, ReplyOutcome.CALL_REPLIED -> WaGreen
                                ReplyOutcome.FAILED, ReplyOutcome.EMERGENCY_BYPASS -> MaterialTheme.colorScheme.error
                                else -> Color.Unspecified
                            },
                        )
                    },
                    trailingContent = { Text(TimeFormat.dateTime(context, e.timestamp), style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}

@Composable
private fun outcomeLabel(o: ReplyOutcome?): String = stringResource(
    when (o) {
        ReplyOutcome.REPLIED -> R.string.outcome_replied
        ReplyOutcome.SKIPPED_GROUP -> R.string.outcome_group
        ReplyOutcome.SKIPPED_EXCLUDED -> R.string.outcome_excluded
        ReplyOutcome.SKIPPED_NOT_SELECTED -> R.string.outcome_not_selected
        ReplyOutcome.SKIPPED_HOURS -> R.string.outcome_hours
        ReplyOutcome.EMERGENCY_BYPASS -> R.string.outcome_emergency
        ReplyOutcome.CALL_DETECTED -> R.string.outcome_call
        ReplyOutcome.CALL_REPLIED -> R.string.outcome_call_replied
        ReplyOutcome.FAILED, null -> R.string.outcome_failed
    }
)

@file:OptIn(ExperimentalLayoutApi::class)

package com.smartautoreply.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartautoreply.app.R
import com.smartautoreply.app.domain.DefaultMessages
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.domain.ScheduleMath
import com.smartautoreply.app.notifications.modeTitle
import com.smartautoreply.app.ui.MainViewModel
import com.smartautoreply.app.ui.TimeFormat
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.components.ClickRow
import com.smartautoreply.app.ui.components.DayChips
import com.smartautoreply.app.ui.components.SectionCard
import com.smartautoreply.app.ui.components.SwitchRow
import com.smartautoreply.app.ui.components.TimePickerDialog
import com.smartautoreply.app.ui.theme.WaBubble
import com.smartautoreply.app.ui.theme.WaBubbleDark
import kotlinx.coroutines.launch

@Composable
fun ModeEditorScreen(vm: MainViewModel, type: ModeType, onBack: () -> Unit, onOpenPrayer: () -> Unit) {
    val context = LocalContext.current
    val modes by vm.modes.collectAsStateWithLifecycle()
    val mode = modes.firstOrNull { it.type == type.name }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    if (mode == null) {
        AppScaffold(title = stringResource(type.titleRes), onBack = onBack) { Box(Modifier.fillMaxSize()) }
        return
    }

    // Editable copies, initialised once from the stored mode.
    var message by rememberSaveable(mode.type) { mutableStateOf(mode.message) }
    var customTitle by rememberSaveable(mode.type) { mutableStateOf(mode.customTitle) }
    var schedEnabled by rememberSaveable(mode.type) { mutableStateOf(mode.scheduleEnabled) }
    var schedStart by rememberSaveable(mode.type) { mutableStateOf(mode.scheduleStartMinute) }
    var schedEnd by rememberSaveable(mode.type) { mutableStateOf(mode.scheduleEndMinute) }
    var schedDays by rememberSaveable(mode.type) { mutableStateOf(mode.scheduleDays) }
    var picking by remember { mutableStateOf<String?>(null) }

    val messageChanged = message.trim() != mode.message || customTitle.trim() != mode.customTitle
    val scheduleChanged = schedEnabled != mode.scheduleEnabled || schedStart != mode.scheduleStartMinute ||
        schedEnd != mode.scheduleEndMinute || schedDays != mode.scheduleDays
    val savedText = stringResource(R.string.saved)

    AppScaffold(title = "${type.emoji}  ${modeTitle(context, mode)}", onBack = onBack, snackbarHostState = snackbar) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            SectionCard {
                SwitchRow(
                    title = stringResource(if (mode.isActive) R.string.mode_is_on else R.string.mode_is_off),
                    subtitle = statusText(mode),
                    checked = mode.isActive,
                    onChange = { vm.setModeActive(type, it) },
                )
            }

            SectionCard(title = stringResource(R.string.auto_reply_message)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (type == ModeType.CUSTOM) {
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it.take(30) },
                            label = { Text(stringResource(R.string.custom_mode_name)) },
                            placeholder = { Text(stringResource(R.string.mode_custom)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it.take(1000) },
                        label = { Text(stringResource(R.string.message)) },
                        minLines = 4,
                        supportingText = { Text("${message.length}/1000 · " + stringResource(R.string.placeholders_hint)) },
                        isError = message.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.templates), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DefaultMessages.templates(type).forEach { t ->
                            AssistChip(onClick = { message = t.text }, label = { Text(t.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { message = DefaultMessages.default(type) }) {
                            Icon(Icons.Filled.Restore, null)
                            Text(" " + stringResource(R.string.restore_default))
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            enabled = messageChanged && message.isNotBlank(),
                            onClick = {
                                vm.saveMessage(type, message, customTitle)
                                scope.launch { snackbar.showSnackbar(savedText) }
                            },
                        ) { Text(stringResource(R.string.save)) }
                    }
                }
            }

            SectionCard(title = stringResource(R.string.preview)) {
                MessagePreview(message.replace("{name}", "Ali").replace("{until}", "13:45"))
            }

            if (type == ModeType.NAMAZ) {
                SectionCard(title = stringResource(R.string.prayer_automation)) {
                    ClickRow(
                        title = stringResource(R.string.prayer_automation_open),
                        value = stringResource(R.string.prayer_automation_desc),
                        onClick = onOpenPrayer,
                    )
                }
            }

            SectionCard(title = stringResource(R.string.automatic_schedule)) {
                SwitchRow(
                    title = stringResource(R.string.schedule_enable),
                    subtitle = stringResource(R.string.schedule_desc),
                    checked = schedEnabled,
                    onChange = { schedEnabled = it },
                )
                AnimatedVisibility(schedEnabled) {
                    Column {
                        ClickRow(stringResource(R.string.start_time), TimeFormat.minuteOfDay(context, schedStart)) { picking = "start" }
                        ClickRow(stringResource(R.string.end_time), TimeFormat.minuteOfDay(context, schedEnd)) { picking = "end" }
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(stringResource(R.string.repeat_on), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(6.dp))
                            DayChips(schedDays) { schedDays = it }
                            if (schedDays and ScheduleMath.ALL_DAYS == 0) {
                                Text(stringResource(R.string.pick_a_day), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            if (schedStart == schedEnd) {
                                Text(stringResource(R.string.start_end_same), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        enabled = scheduleChanged && (!schedEnabled || (schedDays != 0 && schedStart != schedEnd)),
                        onClick = {
                            vm.saveSchedule(type, schedEnabled, schedStart, schedEnd, schedDays)
                            scope.launch { snackbar.showSnackbar(savedText) }
                        },
                    ) { Text(stringResource(R.string.save_schedule)) }
                }
            }
        }
    }

    when (picking) {
        "start" -> TimePickerDialog(schedStart, stringResource(R.string.start_time), { picking = null }) { schedStart = it; picking = null }
        "end" -> TimePickerDialog(schedEnd, stringResource(R.string.end_time), { picking = null }) { schedEnd = it; picking = null }
    }
}

@Composable
private fun MessagePreview(text: String) {
    val dark = MaterialTheme.colorScheme.background.let { it.red + it.green + it.blue < 1.5f }
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.CenterEnd) {
        Text(
            text.ifBlank { "…" },
            color = if (dark) Color.White else Color(0xFF111B21),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(if (dark) WaBubbleDark else WaBubble, RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

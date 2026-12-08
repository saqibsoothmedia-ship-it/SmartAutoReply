package com.smartautoreply.app.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartautoreply.app.R
import com.smartautoreply.app.data.settings.ThemeMode
import com.smartautoreply.app.ui.MainViewModel
import com.smartautoreply.app.ui.TimeFormat
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.components.ChoiceDialog
import com.smartautoreply.app.ui.components.ClickRow
import com.smartautoreply.app.ui.components.SectionCard
import com.smartautoreply.app.ui.components.SwitchRow
import com.smartautoreply.app.ui.components.TimePickerDialog

private enum class Dialog { COOLDOWN, AUTO_OFF, THEME, LANGUAGE, WORK_START, WORK_END }

private val cooldownOptions = listOf(5, 15, 30, 60, 120, 240, 480, 720, 1440)
private val autoOffOptions = listOf(0, 15, 30, 60, 120, 240, 480)
private val languageOptions = listOf("", "en", "ur")

@Composable
fun SettingsScreen(vm: MainViewModel, onOpenPermissions: () -> Unit, onOpenLog: () -> Unit, onOpenAbout: () -> Unit) {
    val context = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').substringBefore(',')

    @Composable
    fun languageLabel(tag: String) = when (tag) {
        "en" -> "English"
        "ur" -> "اردو"
        else -> stringResource(R.string.system_default)
    }

    @Composable
    fun themeLabel(t: ThemeMode) = stringResource(
        when (t) {
            ThemeMode.SYSTEM -> R.string.system_default
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        }
    )

    @Composable
    fun autoOffLabel(m: Int) = if (m == 0) stringResource(R.string.never) else TimeFormat.duration(m)

    AppScaffold(title = stringResource(R.string.tab_settings), large = true) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {

            SectionCard(title = stringResource(R.string.section_auto_reply)) {
                ClickRow(stringResource(R.string.cooldown), stringResource(R.string.cooldown_value, TimeFormat.duration(s.cooldownMinutes))) { dialog = Dialog.COOLDOWN }
                SwitchRow(stringResource(R.string.reply_groups), stringResource(R.string.reply_groups_desc), s.replyToGroups) { v ->
                    vm.updateSettings { it.copy(replyToGroups = v) }
                }
                SwitchRow(stringResource(R.string.allow_multiple), stringResource(R.string.allow_multiple_desc), s.allowMultipleModes) { v ->
                    vm.updateSettings { it.copy(allowMultipleModes = v) }
                }
                ClickRow(stringResource(R.string.manual_auto_off), autoOffLabel(s.manualAutoOffMinutes)) { dialog = Dialog.AUTO_OFF }
            }

            SectionCard(title = stringResource(R.string.working_hours)) {
                SwitchRow(stringResource(R.string.working_hours_enable), stringResource(R.string.working_hours_desc), s.workingHoursEnabled) { v ->
                    vm.updateSettings { it.copy(workingHoursEnabled = v) }
                }
                AnimatedVisibility(s.workingHoursEnabled) {
                    Column {
                        ClickRow(stringResource(R.string.start_time), TimeFormat.minuteOfDay(context, s.workingStartMinute)) { dialog = Dialog.WORK_START }
                        ClickRow(stringResource(R.string.end_time), TimeFormat.minuteOfDay(context, s.workingEndMinute)) { dialog = Dialog.WORK_END }
                    }
                }
            }

            SectionCard(title = stringResource(R.string.section_apps)) {
                SwitchRow("WhatsApp", null, s.enableWhatsApp) { v -> vm.updateSettings { it.copy(enableWhatsApp = v) } }
                SwitchRow("WhatsApp Business", null, s.enableWhatsAppBusiness) { v -> vm.updateSettings { it.copy(enableWhatsAppBusiness = v) } }
            }

            SectionCard(title = stringResource(R.string.section_calls)) {
                SwitchRow(stringResource(R.string.notify_missed_calls), stringResource(R.string.notify_missed_calls_desc), s.notifyMissedCalls) { v ->
                    vm.updateSettings { it.copy(notifyMissedCalls = v) }
                }
                SwitchRow(stringResource(R.string.reply_missed_calls), stringResource(R.string.reply_missed_calls_desc), s.replyToMissedCalls) { v ->
                    vm.updateSettings { it.copy(replyToMissedCalls = v) }
                }
            }

            SectionCard(title = stringResource(R.string.section_notifications)) {
                SwitchRow(stringResource(R.string.notify_mode_changes), null, s.notifyModeChanges) { v -> vm.updateSettings { it.copy(notifyModeChanges = v) } }
                SwitchRow(stringResource(R.string.status_notification), stringResource(R.string.status_notification_desc), s.showStatusNotification) { v ->
                    vm.updateSettings { it.copy(showStatusNotification = v) }
                }
                SwitchRow(stringResource(R.string.notify_each_reply), null, s.notifyEachReply) { v -> vm.updateSettings { it.copy(notifyEachReply = v) } }
                SwitchRow(stringResource(R.string.notify_emergency), stringResource(R.string.notify_emergency_desc), s.notifyEmergency) { v ->
                    vm.updateSettings { it.copy(notifyEmergency = v) }
                }
            }

            SectionCard(title = stringResource(R.string.section_appearance)) {
                ClickRow(stringResource(R.string.theme), themeLabel(s.themeMode)) { dialog = Dialog.THEME }
                ClickRow(stringResource(R.string.language), languageLabel(currentLang)) { dialog = Dialog.LANGUAGE }
            }

            SectionCard(title = stringResource(R.string.section_more)) {
                ClickRow(stringResource(R.string.permissions_setup), icon = Icons.Filled.Shield, onClick = onOpenPermissions)
                ClickRow(stringResource(R.string.activity_log), icon = Icons.Filled.History, onClick = onOpenLog)
                ClickRow(stringResource(R.string.how_it_works), icon = Icons.Filled.Info, onClick = onOpenAbout)
            }
        }
    }

    when (dialog) {
        Dialog.COOLDOWN -> ChoiceDialog(
            stringResource(R.string.cooldown), cooldownOptions, s.cooldownMinutes,
            label = { stringResource(R.string.cooldown_value, TimeFormat.duration(it)) },
            onDismiss = { dialog = null },
        ) { v -> vm.updateSettings { it.copy(cooldownMinutes = v) }; dialog = null }
        Dialog.AUTO_OFF -> ChoiceDialog(
            stringResource(R.string.manual_auto_off), autoOffOptions, s.manualAutoOffMinutes,
            label = { autoOffLabel(it) },
            onDismiss = { dialog = null },
        ) { v -> vm.updateSettings { it.copy(manualAutoOffMinutes = v) }; dialog = null }
        Dialog.THEME -> ChoiceDialog(
            stringResource(R.string.theme), ThemeMode.entries.toList(), s.themeMode,
            label = { themeLabel(it) },
            onDismiss = { dialog = null },
        ) { v -> vm.updateSettings { it.copy(themeMode = v) }; dialog = null }
        Dialog.LANGUAGE -> ChoiceDialog(
            stringResource(R.string.language), languageOptions, currentLang.takeIf { it in languageOptions } ?: "",
            label = { languageLabel(it) },
            onDismiss = { dialog = null },
        ) { tag ->
            dialog = null
            AppCompatDelegate.setApplicationLocales(
                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
            )
        }
        Dialog.WORK_START -> TimePickerDialog(s.workingStartMinute, stringResource(R.string.start_time), { dialog = null }) { v ->
            vm.updateSettings { it.copy(workingStartMinute = v) }; dialog = null
        }
        Dialog.WORK_END -> TimePickerDialog(s.workingEndMinute, stringResource(R.string.end_time), { dialog = null }) { v ->
            vm.updateSettings { it.copy(workingEndMinute = v) }; dialog = null
        }
        null -> Unit
    }
}

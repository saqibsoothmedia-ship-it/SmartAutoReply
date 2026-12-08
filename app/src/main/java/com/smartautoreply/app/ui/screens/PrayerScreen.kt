package com.smartautoreply.app.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartautoreply.app.R
import com.smartautoreply.app.prayer.CalcMethod
import com.smartautoreply.app.prayer.Prayer
import com.smartautoreply.app.prayer.PrayerSettings
import com.smartautoreply.app.prayer.PrayerWindow
import com.smartautoreply.app.ui.MainViewModel
import com.smartautoreply.app.ui.TimeFormat
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.components.ChoiceDialog
import com.smartautoreply.app.ui.components.ClickRow
import com.smartautoreply.app.ui.components.SectionCard
import com.smartautoreply.app.ui.components.StepperRow
import com.smartautoreply.app.ui.components.SwitchRow
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun PrayerScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val p by vm.prayer.collectAsStateWithLifecycle()
    val windows by vm.todayPrayers.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }
    var showMethod by remember { mutableStateOf(false) }
    var editPrayer by remember { mutableStateOf<Prayer?>(null) }
    val locFailed = stringResource(R.string.location_failed)
    val locUpdated = stringResource(R.string.location_updated)

    fun fetchLocation() {
        locating = true
        vm.useCurrentLocation { ok ->
            locating = false
            scope.launch { snackbar.showSnackbar(if (ok) locUpdated else locFailed) }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) fetchLocation()
        else scope.launch { snackbar.showSnackbar(locFailed) }
    }

    AppScaffold(title = stringResource(R.string.tab_prayer), large = true, snackbarHostState = snackbar) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionCard {
                SwitchRow(
                    title = stringResource(R.string.prayer_enable),
                    subtitle = stringResource(R.string.prayer_enable_desc),
                    checked = p.enabled,
                    onChange = { on -> vm.updatePrayer { it.copy(enabled = on) } },
                )
            }

            SectionCard(title = stringResource(R.string.location)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.locationName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            String.format(Locale.US, "%.4f, %.4f", p.latitude, p.longitude),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        enabled = !locating,
                        onClick = {
                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                        },
                    ) {
                        if (locating) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Filled.MyLocation, null)
                        Text(" " + stringResource(R.string.use_my_location))
                    }
                    OutlinedButton(onClick = { showManual = true }) {
                        Icon(Icons.Filled.Edit, null)
                        Text(" " + stringResource(R.string.enter_manually))
                    }
                }
            }

            SectionCard(title = stringResource(R.string.calculation)) {
                ClickRow(stringResource(R.string.calc_method), stringResource(p.method.labelRes)) { showMethod = true }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.asr_juristic), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = p.asrHanafi, onClick = { vm.updatePrayer { it.copy(asrHanafi = true) } }, label = { Text(stringResource(R.string.asr_hanafi)) })
                        FilterChip(selected = !p.asrHanafi, onClick = { vm.updatePrayer { it.copy(asrHanafi = false) } }, label = { Text(stringResource(R.string.asr_shafi)) })
                    }
                }
            }

            SectionCard(title = stringResource(R.string.todays_prayers)) {
                windows.forEachIndexed { i, w ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    PrayerRow(p, w, onToggle = { on ->
                        vm.updatePrayer { s -> s.copy(prayers = s.prayers + (w.prayer to s.config(w.prayer).copy(enabled = on))) }
                    }, onEdit = { editPrayer = w.prayer })
                }
                Text(
                    stringResource(R.string.prayer_tap_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }

            SectionCard(title = stringResource(R.string.jumuah)) {
                StepperRow(stringResource(R.string.jumuah_duration), p.jumuahDurationMinutes, stringResource(R.string.min), 5, 15, 180) { v ->
                    vm.updatePrayer { it.copy(jumuahDurationMinutes = v) }
                }
            }

            Text(
                stringResource(R.string.prayer_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }

    if (showMethod) {
        ChoiceDialog(
            title = stringResource(R.string.calc_method),
            options = CalcMethod.entries.toList(),
            selected = p.method,
            label = { stringResource(it.labelRes) },
            onDismiss = { showMethod = false },
            onSelect = { m -> vm.updatePrayer { it.copy(method = m) }; showMethod = false },
        )
    }
    if (showManual) ManualLocationDialog(p, onDismiss = { showManual = false }) { name, lat, lng ->
        vm.updatePrayer { it.copy(locationName = name, latitude = lat, longitude = lng) }
        showManual = false
    }
    editPrayer?.let { prayer -> PrayerEditDialog(p, prayer, vm) { editPrayer = null } }
}

@Composable
private fun PrayerRow(p: PrayerSettings, w: PrayerWindow, onToggle: (Boolean) -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val cfg = p.config(w.prayer)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(w.prayer.labelRes), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    R.string.prayer_window,
                    TimeFormat.time(context, w.startMillis),
                    TimeFormat.time(context, w.endMillis),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            w.prayerTime.toLocalTime().let { TimeFormat.minuteOfDay(context, it.hour * 60 + it.minute) },
            style = MaterialTheme.typography.titleLarge,
            color = if (cfg.enabled && p.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Switch(checked = cfg.enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun PrayerEditDialog(p: PrayerSettings, prayer: Prayer, vm: MainViewModel, onDismiss: () -> Unit) {
    val cfg = p.config(prayer)
    val min = stringResource(R.string.min)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(prayer.labelRes)) },
        text = {
            Column {
                StepperRow(stringResource(R.string.start_after), cfg.offsetMinutes, min, 5, 0, 120) { v ->
                    vm.updatePrayer { s -> s.copy(prayers = s.prayers + (prayer to s.config(prayer).copy(offsetMinutes = v))) }
                }
                StepperRow(stringResource(R.string.keep_on_for), cfg.durationMinutes, min, 5, 5, 180) { v ->
                    vm.updatePrayer { s -> s.copy(prayers = s.prayers + (prayer to s.config(prayer).copy(durationMinutes = v))) }
                }
                Text(stringResource(R.string.start_after_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun ManualLocationDialog(p: PrayerSettings, onDismiss: () -> Unit, onSave: (String, Double, Double) -> Unit) {
    var name by remember { mutableStateOf(p.locationName) }
    var lat by remember { mutableStateOf(p.latitude.toString()) }
    var lng by remember { mutableStateOf(p.longitude.toString()) }
    val latD = lat.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lngD = lng.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.enter_manually)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.city_name)) }, singleLine = true)
                OutlinedTextField(
                    lat, { lat = it }, label = { Text(stringResource(R.string.latitude)) }, singleLine = true, isError = latD == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    lng, { lng = it }, label = { Text(stringResource(R.string.longitude)) }, singleLine = true, isError = lngD == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(stringResource(R.string.coords_hint), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = latD != null && lngD != null && name.isNotBlank(), onClick = { onSave(name.trim(), latD!!, lngD!!) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

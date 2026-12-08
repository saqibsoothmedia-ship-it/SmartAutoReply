package com.smartautoreply.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartautoreply.app.R
import com.smartautoreply.app.SmartAutoReplyApp
import com.smartautoreply.app.ui.PermissionStatus
import com.smartautoreply.app.ui.SystemIntents
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.theme.WaGreen
import kotlinx.coroutines.launch

@Composable
fun PermissionsScreen(onBack: () -> Unit, onOpenAbout: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(PermissionStatus.read(context)) }
    val refresh = {
        status = PermissionStatus.read(context)
        // Exact-alarm permission may have changed: re-arm alarms with the new precision.
        val c = (context.applicationContext as SmartAutoReplyApp).container
        c.appScope.launch { c.scheduler.rescheduleAll() }
        Unit
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }

    AppScaffold(title = stringResource(R.string.permissions_setup), onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!status.whatsAppInstalled && !status.whatsAppBusinessInstalled) {
                InfoCard(stringResource(R.string.whatsapp_not_found))
            }

            PermissionCard(
                title = stringResource(R.string.perm_listener),
                body = stringResource(R.string.perm_listener_body),
                granted = status.notificationAccess,
                required = true,
                action = stringResource(R.string.open_settings),
                onAction = { SystemIntents.open(context, SystemIntents.notificationAccess()) },
                extra = {
                    if (!status.notificationAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Text(stringResource(R.string.restricted_settings_hint), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { SystemIntents.open(context, SystemIntents.appDetails(context)) }) {
                            Text(stringResource(R.string.open_app_info))
                        }
                    }
                },
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionCard(
                    title = stringResource(R.string.perm_post),
                    body = stringResource(R.string.perm_post_body),
                    granted = status.postNotifications,
                    required = false,
                    action = stringResource(R.string.allow),
                    onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PermissionCard(
                    title = stringResource(R.string.perm_alarm),
                    body = stringResource(R.string.perm_alarm_body),
                    granted = status.exactAlarms,
                    required = false,
                    action = stringResource(R.string.open_settings),
                    onAction = { SystemIntents.open(context, SystemIntents.exactAlarms(context)) },
                )
            }

            PermissionCard(
                title = stringResource(R.string.perm_battery),
                body = stringResource(R.string.perm_battery_body),
                granted = status.batteryUnrestricted,
                required = false,
                action = stringResource(R.string.open_settings),
                onAction = { SystemIntents.open(context, SystemIntents.batterySettings()) },
            )

            PermissionCard(
                title = stringResource(R.string.perm_location),
                body = stringResource(R.string.perm_location_body),
                granted = status.location,
                required = false,
                action = stringResource(R.string.allow),
                onAction = {
                    locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                },
            )

            InfoCard(stringResource(R.string.no_other_permissions))
            TextButton(onClick = onOpenAbout) { Text(stringResource(R.string.how_it_works)) }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    body: String,
    granted: Boolean,
    required: Boolean,
    action: String,
    onAction: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (granted) Icons.Filled.CheckCircle else Icons.Filled.Error,
                    null,
                    tint = if (granted) WaGreen else if (required) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                )
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    stringResource(
                        when {
                            granted -> R.string.granted
                            required -> R.string.required
                            else -> R.string.recommended
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) WaGreen else if (required) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            extra()
            if (!granted) FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun InfoCard(text: String) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp)) {
            Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

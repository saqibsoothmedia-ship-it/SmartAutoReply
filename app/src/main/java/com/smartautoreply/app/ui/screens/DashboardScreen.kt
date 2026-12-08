package com.smartautoreply.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartautoreply.app.R
import com.smartautoreply.app.data.db.ModeEntity
import com.smartautoreply.app.data.db.modeType
import com.smartautoreply.app.data.db.source
import com.smartautoreply.app.domain.ActivationSource
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.notifications.modeTitle
import com.smartautoreply.app.notifications.prayerLabel
import com.smartautoreply.app.ui.MainViewModel
import com.smartautoreply.app.ui.PermissionStatus
import com.smartautoreply.app.ui.TimeFormat
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.theme.WaGreen
import com.smartautoreply.app.ui.theme.WaTeal

@Composable
fun DashboardScreen(
    vm: MainViewModel,
    onOpenMode: (ModeType) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenLog: () -> Unit,
) {
    val context = LocalContext.current
    val modes by vm.modes.collectAsStateWithLifecycle()
    val replies by vm.repliesToday.collectAsStateWithLifecycle()
    val nextPrayer by vm.nextPrayer.collectAsStateWithLifecycle()
    var perms by remember { mutableStateOf(PermissionStatus.read(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { perms = PermissionStatus.read(context) }

    AppScaffold(
        title = stringResource(R.string.app_name),
        large = true,
        actions = { IconButton(onClick = onOpenLog) { Icon(Icons.Filled.History, stringResource(R.string.activity_log)) } },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!perms.notificationAccess || !perms.postNotifications) {
                item {
                    SetupBanner(
                        critical = !perms.notificationAccess,
                        onFix = onOpenPermissions,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            item {
                val active = modes.filter { it.isActive }.sortedBy { it.modeType().priority }
                HeroCard(
                    active = active,
                    repliesToday = replies,
                    nextPrayerText = nextPrayer?.let {
                        stringResource(R.string.next_prayer, stringResource(it.prayer.labelRes), TimeFormat.time(context, it.startMillis))
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                Text(
                    stringResource(R.string.modes),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 20.dp, top = 4.dp),
                )
            }
            items(modes.chunked(2), key = { row -> row.joinToString { it.type } }) { row ->
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { m ->
                        ModeCard(
                            mode = m,
                            onToggle = { on -> vm.setModeActive(m.modeType(), on) },
                            onClick = { onOpenMode(m.modeType()) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                Text(
                    stringResource(R.string.dashboard_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun SetupBanner(critical: Boolean, onFix: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (critical) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null, tint = if (critical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (critical) R.string.banner_access_title else R.string.banner_notif_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(if (critical) R.string.banner_access_body else R.string.banner_notif_body),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onFix) { Text(stringResource(R.string.fix)) }
        }
    }
}

@Composable
private fun HeroCard(active: List<ModeEntity>, repliesToday: Int, nextPrayerText: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val brush = if (active.isNotEmpty()) Brush.linearGradient(listOf(WaTeal, WaGreen))
    else Brush.linearGradient(listOf(Color(0xFF3B4A54), Color(0xFF54656F)))
    Card(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Box(Modifier.background(brush).padding(20.dp).animateContentSize()) {
            Column {
                Text(stringResource(R.string.current_status), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                if (active.isEmpty()) {
                    Text(stringResource(R.string.all_modes_off), color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.all_modes_off_hint), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
                } else {
                    active.forEach { m ->
                        Text(
                            "${m.modeType().emoji}  ${modeTitle(context, m)}",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(statusText(m), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroPill(stringResource(R.string.replies_today, repliesToday))
                    if (nextPrayerText != null) HeroPill(nextPrayerText)
                }
            }
        }
    }
}

@Composable
private fun HeroPill(text: String) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.18f), MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** Human readable activation status for a mode. */
@Composable
fun statusText(m: ModeEntity): String {
    val context = LocalContext.current
    if (!m.isActive) {
        return if (m.scheduleEnabled) stringResource(
            R.string.status_off_scheduled,
            TimeFormat.minuteOfDay(context, m.scheduleStartMinute),
            TimeFormat.minuteOfDay(context, m.scheduleEndMinute),
        ) else stringResource(R.string.status_off)
    }
    val until = if (m.autoOffAt > 0) " · " + stringResource(R.string.status_until, TimeFormat.time(context, m.autoOffAt)) else ""
    return when (m.source()) {
        ActivationSource.PRAYER -> stringResource(R.string.status_on_prayer, prayerLabel(context, m.activeLabel)) + until
        ActivationSource.SCHEDULE -> stringResource(R.string.status_on_schedule) + until
        else -> stringResource(R.string.status_on_manual) + until
    }
}

@Composable
private fun ModeCard(mode: ModeEntity, onToggle: (Boolean) -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container by animateColorAsState(
        if (mode.isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "modeContainer",
    )
    val emojiScale by animateFloatAsState(if (mode.isActive) 1.15f else 1f, spring(dampingRatio = 0.4f), label = "emoji")
    Card(
        onClick = onClick,
        modifier = modifier.height(168.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = if (mode.isActive) 4.dp else 0.dp),
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mode.modeType().emoji, fontSize = 34.sp, modifier = Modifier.scale(emojiScale))
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = mode.isActive,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = WaTeal, checkedThumbColor = Color.White),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                modeTitle(context, mode),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                statusText(mode),
                style = MaterialTheme.typography.bodySmall,
                color = if (mode.isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

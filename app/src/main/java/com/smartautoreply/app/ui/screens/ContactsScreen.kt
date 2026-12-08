@file:OptIn(ExperimentalMaterial3Api::class)

package com.smartautoreply.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartautoreply.app.R
import com.smartautoreply.app.data.db.ContactListType
import com.smartautoreply.app.data.settings.ReplyScope
import com.smartautoreply.app.ui.MainViewModel
import com.smartautoreply.app.ui.components.AppScaffold

/** Opens the system contact picker for a phone number. The picker grants read access to the chosen row only, so no READ_CONTACTS permission is needed. */
private class PickPhoneContact : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) =
        Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

private fun readPicked(context: Context, uri: Uri): Pair<String, String>? = runCatching {
    context.contentResolver.query(
        uri,
        arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
        null, null, null,
    )?.use { c -> if (c.moveToFirst()) (c.getString(0) ?: "") to (c.getString(1) ?: "") else null }
}.getOrNull()

@Composable
fun ContactsScreen(vm: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    val listTypes = listOf(ContactListType.SELECTED, ContactListType.EXCLUDED, ContactListType.EMERGENCY)
    val current = listTypes[tab]

    val picker = rememberLauncherForActivityResult(PickPhoneContact()) { uri ->
        uri?.let { readPicked(context, it) }?.let { (name, phone) -> vm.addContact(current, name, phone) }
    }

    AppScaffold(title = stringResource(R.string.tab_contacts), large = true) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.reply_to), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        ReplyScope.entries.forEachIndexed { i, scope ->
                            SegmentedButton(
                                selected = settings.replyScope == scope,
                                onClick = { vm.updateSettings { it.copy(replyScope = scope) } },
                                shape = SegmentedButtonDefaults.itemShape(i, ReplyScope.entries.size),
                            ) {
                                Text(stringResource(if (scope == ReplyScope.EVERYONE) R.string.scope_everyone else R.string.scope_selected))
                            }
                        }
                    }
                }
            }
            item {
                TabRow(selectedTabIndex = tab) {
                    listOf(R.string.list_selected, R.string.list_excluded, R.string.list_emergency).forEachIndexed { i, res ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(res)) })
                    }
                }
            }
            item {
                Text(
                    stringResource(
                        when (current) {
                            ContactListType.SELECTED -> R.string.list_selected_desc
                            ContactListType.EXCLUDED -> R.string.list_excluded_desc
                            ContactListType.EMERGENCY -> R.string.list_emergency_desc
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                if (current == ContactListType.SELECTED && settings.replyScope == ReplyScope.EVERYONE) {
                    Text(
                        stringResource(R.string.selected_inactive_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { runCatching { picker.launch(Unit) } }) {
                        Icon(Icons.Filled.ContactPhone, null)
                        Text(" " + stringResource(R.string.pick_contact))
                    }
                    OutlinedButton(onClick = { showAdd = true }) {
                        Icon(Icons.Filled.Add, null)
                        Text(" " + stringResource(R.string.add_manually))
                    }
                }
            }
            val shown = contacts.filter { it.listType == current.name }
            if (shown.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_contacts),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { rule ->
                val support: (@Composable () -> Unit)? =
                    if (rule.name.isNotBlank() && rule.phone.isNotBlank()) { { Text(rule.phone) } } else null
                ListItem(
                    headlineContent = { Text(rule.name.ifBlank { rule.phone }) },
                    supportingContent = support,
                    trailingContent = {
                        IconButton(onClick = { vm.removeContact(rule) }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                )
            }
            item {
                Text(
                    stringResource(R.string.contact_matching_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(stringResource(R.string.add_manually)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.contact_name)) }, singleLine = true)
                    OutlinedTextField(
                        phone, { phone = it }, label = { Text(stringResource(R.string.phone_optional)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                    Text(stringResource(R.string.contact_name_hint), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() || phone.isNotBlank(), onClick = {
                    vm.addContact(current, name, phone)
                    showAdd = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

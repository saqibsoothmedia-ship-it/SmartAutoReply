package com.smartautoreply.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartautoreply.app.R
import com.smartautoreply.app.ui.components.AppScaffold
import com.smartautoreply.app.ui.components.SectionCard

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val sections = listOf(
        R.string.about_how_title to R.string.about_how_body,
        R.string.about_works_title to R.string.about_works_body,
        R.string.about_limits_title to R.string.about_limits_body,
        R.string.about_calls_title to R.string.about_calls_body,
        R.string.about_contacts_title to R.string.about_contacts_body,
        R.string.about_reliability_title to R.string.about_reliability_body,
        R.string.about_privacy_title to R.string.about_privacy_body,
    )
    AppScaffold(title = stringResource(R.string.how_it_works), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            sections.forEach { (title, body) ->
                SectionCard(title = stringResource(title)) {
                    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

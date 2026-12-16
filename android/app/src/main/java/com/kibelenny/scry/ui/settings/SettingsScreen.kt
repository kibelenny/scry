package com.kibelenny.scry.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kibelenny.scry.app
import com.kibelenny.scry.secure.SecretStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onPairAgain: () -> Unit) {
    val app = LocalContext.current.app
    val tv by app.tv.savedTv.collectAsStateWithLifecycle()
    // Only the last 4 characters are ever shown; the key itself stays encrypted.
    var keyTail by remember { mutableStateOf(app.secrets.get(SecretStore.YOUTUBE_API_KEY)?.takeLast(4)) }
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("YouTube search")
            Text(
                if (keyTail != null) "API key saved (ends in …$keyTail). It's stored encrypted on this phone."
                else "Searching inside scry needs a YouTube Data API key. Without one, sharing links still works.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.trim() },
                label = { Text(if (keyTail != null) "Replace the key" else "YouTube API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().testTag("api-key"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        app.secrets.put(SecretStore.YOUTUBE_API_KEY, input)
                        keyTail = input.takeLast(4)
                        input = ""
                        message = "Key saved."
                    },
                    enabled = input.length >= 20,
                ) { Text("Save key") }
                if (keyTail != null) {
                    TextButton(onClick = {
                        app.secrets.remove(SecretStore.YOUTUBE_API_KEY)
                        keyTail = null
                        message = "Key removed."
                    }) { Text("Remove") }
                }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
            Text(
                "YouTube allows 100 searches a day for a key. Searches are remembered for 3 days, so repeating one is free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Section("TV")
            Text(tv?.let { "Paired with ${it.name} (${it.host})." } ?: "No TV paired.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { app.tv.forget(); onPairAgain() }) { Text("Pair another TV") }
        }
    }
}

@Composable
private fun Section(title: String) =
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

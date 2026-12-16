package com.kibelenny.scry.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kibelenny.scry.app
import com.kibelenny.scry.secure.SecretStore
import com.kibelenny.scry.ui.common.Group
import com.kibelenny.scry.ui.common.GroupDivider
import com.kibelenny.scry.ui.common.PillField
import com.kibelenny.scry.ui.common.PrimaryPill
import com.kibelenny.scry.ui.common.SectionLabel
import com.kibelenny.scry.ui.theme.LocalStatusColors
import kotlinx.coroutines.launch

private const val SOURCE_URL = "https://github.com/kibelenny/scry"

/** Settings (docs/design/settings.png): the TV, the YouTube key, about. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onPairAgain: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val tv by app.tv.savedTv.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    // Only the last 4 characters are ever shown; the key itself stays encrypted.
    var keyTail by remember { mutableStateOf(app.secrets.get(SecretStore.YOUTUBE_API_KEY)?.takeLast(4)) }
    var editing by remember { mutableStateOf(keyTail == null) }
    var input by remember { mutableStateOf("") }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    fun say(message: String) { scope.launch { snackbar.showSnackbar(message) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            SectionLabel("TV")
            Group {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape)
                            .background(if (tv != null) LocalStatusColors.current.connected else LocalStatusColors.current.off),
                    )
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(tv?.name ?: "No TV paired", style = MaterialTheme.typography.titleMedium)
                        tv?.let { Text("Paired · ${it.host}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                GroupDivider()
                SettingRow(
                    "Pair another TV",
                    "Forgets this one: pairing it again needs the code on the TV.",
                    onClick = { app.tv.forget(); onPairAgain() },
                    titleColor = MaterialTheme.colorScheme.primary,
                )
            }

            SectionLabel("YouTube search", Modifier.padding(top = 16.dp))
            Group {
                SettingRow(
                    "API key",
                    keyTail?.let { "Saved · ends in …$it" } ?: "Not set: sharing links still works without one",
                ) {
                    if (!editing) TextButton(onClick = { editing = true }) { Text(if (keyTail == null) "Add" else "Change") }
                }
                if (editing) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PillField(
                            value = input,
                            onValueChange = { input = it.trim() },
                            placeholder = "Paste the YouTube API key",
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            modifier = Modifier.testTag("api-key"),
                        )
                        PrimaryPill("Save key", {
                            app.secrets.put(SecretStore.YOUTUBE_API_KEY, input)
                            keyTail = input.takeLast(4)
                            input = ""
                            editing = false
                            say("Key saved")
                        }, enabled = input.length >= 20)
                        Row {
                            if (keyTail != null) {
                                TextButton(onClick = { editing = false; input = "" }) { Text("Cancel") }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = {
                                    app.secrets.remove(SecretStore.YOUTUBE_API_KEY)
                                    keyTail = null
                                    say("Key removed")
                                }) { Text("Remove key", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
                GroupDivider()
                SettingRow("Daily limit", "100 searches a day, shared by every phone using this key. Repeated searches are free for 3 days.")
                GroupDivider()
                SettingRow("Clear search history", null, onClick = {
                    scope.launch { app.youtube.clearHistory(); snackbar.showSnackbar("Search history cleared") }
                })
            }

            SectionLabel("About", Modifier.padding(top = 16.dp))
            Group {
                SettingRow("Version", null) {
                    Text(version, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GroupDivider()
                SettingRow("Source code", "github.com/kibelenny/scry", onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)))
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        trailing()
    }
}

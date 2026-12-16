package com.kibelenny.scry.ui.pair

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kibelenny.scry.app
import com.kibelenny.scry.tv.FoundTv

private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val ANDROID_17 = 37

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairScreen(onPaired: () -> Unit) {
    val context = LocalContext.current
    val vm = viewModel { PairViewModel(context.app) }
    val state by vm.state.collectAsStateWithLifecycle()

    // Android 17+ asks before an app may talk to devices on the local network.
    val needsPermission = Build.VERSION.SDK_INT >= ANDROID_17
    var granted by remember {
        mutableStateOf(!needsPermission || context.checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED)
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) { if (granted) vm.discover() else request.launch(LOCAL_NETWORK) }
    LaunchedEffect(state.paired) { if (state.paired) onPaired() }

    Scaffold(topBar = { TopAppBar(title = { Text("Pair with your TV") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                !granted -> NeedsPermission { request.launch(LOCAL_NETWORK) }
                state.pairingWith != null -> EnterCode(state.pairingWith!!, state.busy, vm::submitCode, vm::cancel)
                else -> ChooseTv(state, vm::pair)
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("error"))
            }
        }
    }
}

@Composable
private fun NeedsPermission(onAsk: () -> Unit) {
    Text("scry talks to your TV over Wi-Fi, so it needs permission to reach devices on your local network.")
    Button(onClick = onAsk) { Text("Allow") }
}

@Composable
private fun ChooseTv(state: PairState, onPair: (FoundTv) -> Unit) {
    Text("Your phone and TV must be on the same Wi-Fi. Pick your TV:", style = MaterialTheme.typography.bodyLarge)
    if (state.found.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Looking for TVs…")
        }
    }
    state.found.forEach { tv ->
        OutlinedCard(onClick = { onPair(tv) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = { Text(tv.name) },
                supportingContent = { Text(tv.host) },
                leadingContent = { Icon(Icons.Filled.Tv, contentDescription = null) },
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    var ip by rememberSaveable { mutableStateOf("") }
    Text("Not listed? Enter its IP address (TV Settings, Network).", style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = ip,
        onValueChange = { ip = it.trim() },
        label = { Text("TV IP address") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { if (ip.isNotEmpty()) onPair(FoundTv(ip, ip)) }),
        modifier = Modifier.fillMaxWidth().testTag("ip"),
    )
    Button(onClick = { onPair(FoundTv(ip, ip)) }, enabled = ip.isNotEmpty() && !state.busy) {
        Text(if (state.busy) "Connecting…" else "Pair")
    }
}

@Composable
private fun EnterCode(tv: FoundTv, busy: Boolean, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    Text("Look at ${tv.name}: it shows a 6-character code.", style = MaterialTheme.typography.bodyLarge)
    OutlinedTextField(
        value = code,
        onValueChange = { v -> code = v.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6) },
        label = { Text("Code on the TV") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 6.sp),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (code.length == 6) onSubmit(code) }),
        modifier = Modifier.fillMaxWidth().testTag("code"),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { onSubmit(code) }, enabled = code.length == 6 && !busy) {
            Text(if (busy) "Pairing…" else "Pair")
        }
        TextButton(onClick = onCancel, enabled = !busy) { Text("Cancel") }
    }
}

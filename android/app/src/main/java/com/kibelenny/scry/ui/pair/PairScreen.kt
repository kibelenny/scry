package com.kibelenny.scry.ui.pair

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kibelenny.scry.app
import com.kibelenny.scry.tv.FoundTv
import com.kibelenny.scry.ui.common.Group
import com.kibelenny.scry.ui.common.GroupDivider
import com.kibelenny.scry.ui.common.LogoBar
import com.kibelenny.scry.ui.common.PillField
import com.kibelenny.scry.ui.common.PrimaryPill

private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val ANDROID_17 = 37
private const val CODE_LENGTH = 6

/** Pairing, in two steps (docs/design/pair-choose.png, pair-code.png): pick a TV, then type its code. */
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

    val tv = state.pairingWith
    BackHandler(enabled = tv != null && !state.busy) { vm.cancel() }

    // A Surface, not just a background: it also sets the text colour (onBackground) for everything inside.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        LogoBar(onBack = if (tv != null && !state.busy) vm::cancel else null)
        when {
            !granted -> NeedsPermission { request.launch(LOCAL_NETWORK) }
            tv != null -> EnterCode(tv, state.busy, state.error, vm::submitCode, onNewCode = { vm.pair(tv) })
            else -> ChooseTv(state, vm::pair)
        }
    } }
}

@Composable
private fun Title(title: String, subtitle: String) {
    Spacer(Modifier.height(8.dp))
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(8.dp))
    Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(message: String?) {
    message?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("error"))
    }
}

@Composable
private fun ColumnScope.NeedsPermission(onAsk: () -> Unit) {
    Title("Allow scry on your network", "scry talks to your TV over Wi-Fi, so it needs permission to reach devices on your local network.")
    Spacer(Modifier.weight(1f))
    PrimaryPill("Allow", onAsk, Modifier.padding(bottom = 16.dp))
}

@Composable
private fun ColumnScope.ChooseTv(state: PairState, onPair: (FoundTv) -> Unit) {
    var manual by rememberSaveable { mutableStateOf(false) }
    var ip by rememberSaveable { mutableStateOf("") }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Title("Pick your TV", "Your phone and TV need to be on the same Wi-Fi.")
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Found on this Wi-Fi", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            if (state.busy || state.found.isEmpty()) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(
                    if (state.busy) "Connecting…" else "Looking…", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.found.isNotEmpty()) {
            Group {
                state.found.forEachIndexed { i, tv ->
                    if (i > 0) GroupDivider()
                    TvRow(tv, enabled = !state.busy) { onPair(tv) }
                }
            }
        }
        ErrorText(state.error)
        Spacer(Modifier.height(16.dp))
        if (!manual) {
            TextButton(onClick = { manual = true }) { Text("Don't see it? Enter the address") }
        } else {
            Text(
                "The address is in the TV's Settings, under Network.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
            PillField(
                value = ip,
                onValueChange = { ip = it.trim() },
                placeholder = "TV address, like 192.168.1.50",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (ip.isNotEmpty()) onPair(FoundTv(ip, ip)) }),
                modifier = Modifier.testTag("ip"),
            )
            Spacer(Modifier.height(12.dp))
            PrimaryPill("Pair", { onPair(FoundTv(ip, ip)) }, enabled = ip.isNotEmpty() && !state.busy)
        }
    }
    Text(
        "Make sure the TV is on, not on standby.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
    )
}

@Composable
private fun TvRow(tv: FoundTv, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Filled.Tv, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(tv.name, style = MaterialTheme.typography.titleMedium)
            Text("Android TV · ${tv.host}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ColumnScope.EnterCode(tv: FoundTv, busy: Boolean, error: String?, onSubmit: (String) -> Unit, onNewCode: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Title("Type the code on the TV", "${tv.name} is showing a 6-character code.")
        Spacer(Modifier.height(32.dp))
        CodeBoxes(code, onChange = { code = it }, onDone = { if (code.length == CODE_LENGTH) onSubmit(code) })
        Spacer(Modifier.height(16.dp))
        Text("Letters A–F and numbers 0–9.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ErrorText(error)
    }
    PrimaryPill(if (busy) "Pairing…" else "Pair", { onSubmit(code) }, Modifier.testTag("pair"), enabled = code.length == CODE_LENGTH && !busy)
    TextButton(onClick = { code = ""; onNewCode() }, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp)) {
        Text("Show a new code", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Six boxes drawn over one hidden text field: uppercase hex only, paste fills them all. */
@Composable
private fun CodeBoxes(code: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    BasicTextField(
        value = TextFieldValue(code, TextRange(code.length)),
        onValueChange = { v -> onChange(v.text.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(CODE_LENGTH)) },
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused }.testTag("code"),
        decorationBox = { _ ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(CODE_LENGTH) { i ->
                    val current = focused && i == code.length.coerceAtMost(CODE_LENGTH - 1)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                if (current) 2.dp else 1.dp,
                                if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                MaterialTheme.shapes.medium,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(code.getOrNull(i)?.toString() ?: "", style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        },
    )
}

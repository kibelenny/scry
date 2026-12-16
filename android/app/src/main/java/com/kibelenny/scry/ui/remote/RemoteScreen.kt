package com.kibelenny.scry.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kibelenny.scry.app
import com.kibelenny.scry.atv.Direction
import com.kibelenny.scry.tv.Connection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A held arrow or volume key repeats after this long… */
private const val REPEAT_DELAY_MS = 400L

/** …every this often. */
private const val REPEAT_EVERY_MS = 120L

/** Holding OK this long sends a long press (START_LONG, then END_LONG on release). */
private const val LONG_PRESS_MS = 500L

/** The phone remote: D-pad, navigation, media, volume, power and a keyboard for search boxes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    onPairAgain: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val vm: RemoteViewModel = viewModel { RemoteViewModel(context.app) }
    val saved by vm.savedTv.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var keyboard by rememberSaveable { mutableStateOf(false) }

    // While the remote is on screen, the phone's own volume keys turn the TV's volume (see MainActivity).
    DisposableEffect(Unit) {
        context.app.volumeKeysToTv = true
        onDispose { context.app.volumeKeysToTv = false }
    }

    // One snackbar at a time: errors that arrive while one is showing are dropped.
    LaunchedEffect(vm, snackbar) {
        var showing = false
        vm.errors.collect { message ->
            if (!showing) {
                showing = true
                launch {
                    try {
                        snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
                    } finally {
                        showing = false
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(saved?.name ?: "scry") },
                actions = {
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Filled.Search, "Search YouTube") }
                    IconButton(onClick = onOpenApps) { Icon(Icons.Filled.Apps, "Apps") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Settings") }, onClick = { menu = false; onOpenSettings() })
                        DropdownMenuItem(text = { Text("Pair another TV") }, onClick = {
                            menu = false; vm.forget(); onPairAgain()
                        })
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            StatusChip(connection, onRetry = vm::connect, onPairAgain = { vm.forget(); onPairAgain() })

            Row(
                Modifier.widthIn(max = 340.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundKey(
                    "Power", Icons.Filled.PowerSettingsNew,
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                ) { vm.key("POWER") }
                RoundKey("Keyboard", Icons.Filled.Keyboard) { keyboard = true }
            }

            DPad(vm)

            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                RoundKey("Back", Icons.AutoMirrored.Filled.ArrowBack, size = 64.dp) { vm.key("BACK") }
                RoundKey("Home", Icons.Filled.Home, size = 64.dp) { vm.key("HOME") }
                RoundKey("Settings", Icons.Filled.Settings, size = 64.dp) { vm.key("SETTINGS") }
            }

            Row(
                Modifier.widthIn(max = 340.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundKey("Previous", Icons.Filled.SkipPrevious, size = 48.dp, tonal = false) { vm.key("previous") }
                RoundKey("Rewind", Icons.Filled.FastRewind, size = 52.dp, tonal = false) { vm.key("rewind") }
                RoundKey(
                    "Play or pause", Icons.Filled.PlayArrow, size = 68.dp,
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                ) { vm.key("pause") }
                RoundKey("Fast forward", Icons.Filled.FastForward, size = 52.dp, tonal = false) { vm.key("ff") }
                RoundKey("Next", Icons.Filled.SkipNext, size = 48.dp, tonal = false) { vm.key("next") }
            }

            VolumeBar(vm)
            Spacer(Modifier.height(8.dp))
        }
    }

    if (keyboard) KeyboardSheet(vm, onDismiss = { keyboard = false })
}

@Composable
private fun StatusChip(connection: Connection, onRetry: () -> Unit, onPairAgain: () -> Unit) {
    val label = when (connection) {
        Connection.NoTv -> "No TV paired"
        Connection.Idle -> "Not connected"
        Connection.Connecting -> "Connecting…"
        is Connection.Connected -> when (connection.tv.on) {
            false -> "Connected · TV is off"
            else -> "Connected" + (connection.tv.currentApp?.let { " · $it" } ?: "")
        }
        is Connection.Failed -> connection.message
    }
    val dot = when (connection) {
        is Connection.Connected -> if (connection.tv.on == false) MaterialTheme.colorScheme.outline else Color(0xFF2E9D57)
        is Connection.Failed -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AssistChip(
            onClick = onRetry,
            label = { Text(label, textAlign = TextAlign.Center) },
            leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(dot)) },
            modifier = Modifier.testTag("status"),
        )
        if (connection is Connection.Failed) {
            if (connection.needsPairing) TextButton(onClick = onPairAgain) { Text("Pair again") }
            else TextButton(onClick = onRetry) { Text("Retry now") }
        }
    }
}

/**
 * Press handling shared by every key, with a ripple and haptics:
 * - [onTap]: a short press, sent on release.
 * - [onHoldTick]: instead of [onTap], sent at once on press and repeated while held (arrows, volume).
 * - [onLongStart] / [onLongEnd]: a hold past [LONG_PRESS_MS] sends these instead of [onTap].
 */
@Composable
private fun Modifier.remoteKey(
    label: String,
    shape: Shape,
    onTap: (() -> Unit)? = null,
    onHoldTick: (() -> Unit)? = null,
    onLongStart: (() -> Unit)? = null,
    onLongEnd: (() -> Unit)? = null,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val tick by rememberUpdatedState(onHoldTick)
    val longStart by rememberUpdatedState(onLongStart)
    val longEnd by rememberUpdatedState(onLongEnd)
    return this
        .clip(shape)
        .indication(interaction, ripple())
        .semantics {
            contentDescription = label
            role = Role.Button
            onClick { (tap ?: tick)?.invoke(); true }
        }
        .pointerInput(Unit) {
            detectTapGestures(onPress = { offset ->
                val press = PressInteraction.Press(offset)
                interaction.emit(press)
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                var longPressed = false
                val holding = scope.launch {
                    tick?.let { send ->
                        send()
                        delay(REPEAT_DELAY_MS)
                        while (true) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            send()
                            delay(REPEAT_EVERY_MS)
                        }
                    }
                    longStart?.let { start ->
                        delay(LONG_PRESS_MS)
                        longPressed = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        start()
                    }
                }
                val released = tryAwaitRelease()
                holding.cancel()
                interaction.emit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                when {
                    longPressed -> longEnd?.invoke()
                    released && tick == null -> tap?.invoke()
                }
            })
        }
}

@Composable
private fun RoundKey(
    label: String,
    icon: ImageVector,
    size: Dp = 56.dp,
    tonal: Boolean = true,
    container: Color = if (tonal) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
    content: Color = if (tonal) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
    onTap: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        modifier = Modifier
            .size(size)
            .testTag("key-$label")
            .remoteKey(label, CircleShape, onTap = onTap),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.45f))
        }
    }
}

/** The ring of arrows with OK in the middle. Arrows repeat while held; holding OK long-presses it. */
@Suppress("DEPRECATION") // a D-pad's left is left in every language, so not the auto-mirrored arrows
@Composable
private fun DPad(vm: RemoteViewModel) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 1.dp,
        modifier = Modifier.size(264.dp).testTag("dpad"),
    ) {
        Box(Modifier.fillMaxSize()) {
            Arrow("Up", Icons.Filled.KeyboardArrowUp, Alignment.TopCenter) { vm.repeat("DPAD_UP") }
            Arrow("Down", Icons.Filled.KeyboardArrowDown, Alignment.BottomCenter) { vm.repeat("DPAD_DOWN") }
            Arrow("Left", Icons.Filled.KeyboardArrowLeft, AbsoluteAlignment.CenterLeft) { vm.repeat("DPAD_LEFT") }
            Arrow("Right", Icons.Filled.KeyboardArrowRight, AbsoluteAlignment.CenterRight) { vm.repeat("DPAD_RIGHT") }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(104.dp)
                    .testTag("key-OK")
                    .remoteKey(
                        "OK", CircleShape,
                        onTap = { vm.key("DPAD_CENTER") },
                        onLongStart = { vm.key("DPAD_CENTER", Direction.START_LONG) },
                        onLongEnd = { vm.key("DPAD_CENTER", Direction.END_LONG) },
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("OK", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.Arrow(label: String, icon: ImageVector, alignment: Alignment, onHoldTick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .align(alignment)
            .size(80.dp)
            .testTag("key-$label")
            .remoteKey(label, CircleShape, onHoldTick = onHoldTick),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Volume down, mute and up in one pill. Volume may go over HDMI-CEC, so no level is shown. */
@Composable
private fun VolumeBar(vm: RemoteViewModel) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.height(64.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            VolumeKey("Volume down", Icons.AutoMirrored.Filled.VolumeDown, onHoldTick = { vm.repeat("VOLUME_DOWN") })
            VolumeKey("Mute", Icons.AutoMirrored.Filled.VolumeOff, onTap = { vm.key("VOLUME_MUTE") })
            VolumeKey("Volume up", Icons.AutoMirrored.Filled.VolumeUp, onHoldTick = { vm.repeat("VOLUME_UP") })
        }
    }
}

@Composable
private fun VolumeKey(label: String, icon: ImageVector, onTap: (() -> Unit)? = null, onHoldTick: (() -> Unit)? = null) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 80.dp, height = 56.dp)
            .testTag("key-$label")
            .remoteKey(label, RoundedCornerShape(28.dp), onTap = onTap, onHoldTick = onHoldTick),
    ) {
        Icon(icon, contentDescription = null)
    }
}

/**
 * Types into the TV's focused text field. Each change replaces the field's text on the TV shortly
 * after typing stops; Search sends Enter; Delete sends the TV a backspace.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyboardSheet(vm: RemoteViewModel, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val focus = remember { FocusRequester() }
    var text by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Type on the TV", style = MaterialTheme.typography.titleMedium)
            Text(
                "First select a search box on the TV, so the TV's keyboard is showing. " +
                    "What you type here replaces the text in that box.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; vm.typed(it) },
                singleLine = true,
                placeholder = { Text("Search for…") },
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        IconButton(onClick = { text = ""; vm.typed("") }) { Icon(Icons.Filled.Clear, "Clear") }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    vm.submit(text)
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("keyboard-text"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        vm.backspace(text)
                        text = text.dropLast(1)
                    },
                    modifier = Modifier.weight(1f).testTag("keyboard-delete"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null)
                    Text("  Delete")
                }
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        vm.submit(text)
                    },
                    modifier = Modifier.weight(1f).testTag("keyboard-search"),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Text("  Search")
                }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

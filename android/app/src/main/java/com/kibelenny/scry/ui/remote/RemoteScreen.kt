package com.kibelenny.scry.ui.remote

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kibelenny.scry.app
import com.kibelenny.scry.atv.APPS
import com.kibelenny.scry.atv.Direction
import com.kibelenny.scry.tv.Connection
import com.kibelenny.scry.ui.apps.appLabel
import com.kibelenny.scry.ui.common.Orb
import com.kibelenny.scry.ui.theme.LocalIsDark
import com.kibelenny.scry.ui.theme.LocalStatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A held arrow or volume key repeats after this long… */
private const val REPEAT_DELAY_MS = 400L

/** …every this often. */
private const val REPEAT_EVERY_MS = 120L

/** Holding OK this long sends a long press (START_LONG, then END_LONG on release). */
private const val LONG_PRESS_MS = 500L

/** Keys that can't do anything right now (connection lost, TV off) are drawn at this opacity. */
private const val DIMMED = 0.4f

/**
 * The phone remote, in the Ember design (docs/design/remote.png): the header and the rarely used Power
 * and Keyboard at the top; every other key on one raised panel at the bottom, in the thumb's reach. The
 * panel fits its keys and spare height goes between the two, so there's no empty stretch inside the panel.
 */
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

    // Lost: nothing can reach the TV. TV off: only Power can help. Connecting: presses queue, so keys stay live.
    val lost = connection is Connection.Failed || connection == Connection.Idle || connection == Connection.NoTv
    val tvOff = (connection as? Connection.Connected)?.tv?.on == false
    val goPair = { vm.forget(); onPairAgain() }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0)) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val screen = maxHeight
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = screen),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp)) {
                    Header(onOpenApps, onOpenSearch, onOpenSettings, onPairAgain = goPair)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        saved?.name ?: "scry",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Status(connection, saved?.name, onRetry = vm::connect, onPairAgain = goPair)
                    Spacer(Modifier.height(20.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PillKey(
                            "Power", Icons.Filled.PowerSettingsNew, enabled = !lost,
                            iconTint = LocalStatusColors.current.power, modifier = Modifier.weight(1f),
                        ) { vm.key("POWER") }
                        PillKey("Keyboard", Icons.Filled.Keyboard, enabled = !lost && !tvOff, modifier = Modifier.weight(1f)) {
                            keyboard = true
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                Panel(vm, enabled = !lost && !tvOff, okSolid = !lost)
            }
        }
    }

    if (keyboard) KeyboardSheet(vm, onDismiss = { keyboard = false })
}

@Composable
private fun Header(onOpenApps: () -> Unit, onOpenSearch: () -> Unit, onOpenSettings: () -> Unit, onPairAgain: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(4.dp))
        Orb(24.dp)
        Spacer(Modifier.width(10.dp))
        Text("scry", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onOpenApps) { Icon(Icons.Filled.Apps, "Apps") }
        IconButton(onClick = onOpenSearch) { Icon(Icons.Filled.Search, "Search YouTube") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Settings") }, onClick = { menu = false; onOpenSettings() })
                DropdownMenuItem(text = { Text("Pair another TV") }, onClick = { menu = false; onPairAgain() })
            }
        }
    }
}

/** The TV app in front, by its friendly name when scry knows it. */
private fun appName(pkg: String): String = when (pkg) {
    "com.gathin.tvhome" -> "Home screen"
    else -> APPS.entries.firstOrNull { it.value == pkg }?.let { appLabel(it.key) } ?: pkg
}

@Composable
private fun Status(connection: Connection, tvName: String?, onRetry: () -> Unit, onPairAgain: () -> Unit) {
    val colors = LocalStatusColors.current
    val (dot, line1, line2) = when (connection) {
        Connection.NoTv -> Triple(colors.off, "No TV paired", null)
        Connection.Idle -> Triple(colors.off, "Not connected", null)
        Connection.Connecting -> Triple(colors.connecting, "Connecting to ${tvName ?: "the TV"}…", null)
        is Connection.Connected -> when (connection.tv.on) {
            false -> Triple(colors.off, "TV is off or asleep", null)
            else -> Triple(colors.connected, "Connected" + (connection.tv.currentApp?.let { " · ${appName(it)}" } ?: ""), null)
        }
        is Connection.Failed ->
            if (connection.needsPairing) Triple(MaterialTheme.colorScheme.error, "This TV needs pairing again", connection.message)
            else Triple(colors.connecting, "Lost the connection", connection.message)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(start = 4.dp).testTag("status"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                line1, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            line2?.let {
                Text(
                    it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (connection is Connection.Failed || connection == Connection.Idle) {
            Spacer(Modifier.width(8.dp))
            val pair = (connection as? Connection.Failed)?.needsPairing == true
            OutlinedButton(onClick = if (pair) onPairAgain else onRetry) { Text(if (pair) "Pair again" else "Retry now") }
        }
    }
}

/** The raised panel with the D-pad, navigation, media and volume, with a fixed 24 dp rhythm. */
@Composable
private fun Panel(vm: RemoteViewModel, enabled: Boolean, okSolid: Boolean) {
    val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, Brush.verticalGradient(0f to MaterialTheme.colorScheme.outlineVariant, 0.08f to Color.Transparent), shape),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp)
                .alpha(if (enabled) 1f else DIMMED),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DPad(vm, enabled, okSolid)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LabelledKey("Back", Icons.AutoMirrored.Filled.ArrowBack, enabled) { vm.key("BACK") }
                LabelledKey("Home", Icons.Filled.Home, enabled) { vm.key("HOME") }
                LabelledKey("TV settings", Icons.Filled.Settings, enabled) { vm.key("SETTINGS") }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleKey("Previous", Icons.Filled.SkipPrevious, 56.dp, enabled) { vm.key("previous") }
                CircleKey("Rewind", Icons.Filled.FastRewind, 56.dp, enabled) { vm.key("rewind") }
                CircleKey(
                    "Play or pause", PlayPause, 72.dp, enabled,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) { vm.key("pause") }
                CircleKey("Fast forward", Icons.Filled.FastForward, 56.dp, enabled) { vm.key("ff") }
                CircleKey("Next", Icons.Filled.SkipNext, 56.dp, enabled) { vm.key("next") }
            }
            VolumeRocker(vm, enabled)
        }
    }
}

/** The raised edge: a lighter top edge in dark, a darker bottom edge in light. */
@Composable
private fun raisedEdge(): Brush {
    val edge = MaterialTheme.colorScheme.surfaceContainerHighest
    return if (LocalIsDark.current) Brush.verticalGradient(0f to edge, 0.25f to Color.Transparent)
    else Brush.verticalGradient(0.75f to Color.Transparent, 1f to edge)
}

/** A raised key; pressed, it sinks (darker fill, no edge, 97% scale). See [remoteKey] for the press handling. */
@Composable
private fun RemoteKey(
    label: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    raised: Boolean = true,
    onTap: (() -> Unit)? = null,
    onHoldTick: (() -> Unit)? = null,
    onLongStart: (() -> Unit)? = null,
    onLongEnd: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    val edge = raisedEdge()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .testTag("key-$label")
            .clip(shape)
            .background(if (pressed) MaterialTheme.colorScheme.surfaceContainerLow else color)
            .then(if (pressed || !raised) Modifier else Modifier.border(1.dp, edge, shape))
            .remoteKey(label, interaction, enabled, onTap, onHoldTick, onLongStart, onLongEnd),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

@Composable
private fun PillKey(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    onTap: () -> Unit,
) {
    RemoteKey(label, CircleShape, modifier.height(56.dp).alpha(if (enabled) 1f else DIMMED), enabled, onTap = onTap) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun RowScope.LabelledKey(label: String, icon: ImageVector, enabled: Boolean, onTap: () -> Unit) {
    RemoteKey(label, RoundedCornerShape(20.dp), Modifier.weight(1f).height(64.dp), enabled, onTap = onTap) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CircleKey(
    label: String,
    icon: ImageVector,
    size: Dp,
    enabled: Boolean,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onTap: () -> Unit,
) {
    RemoteKey(label, CircleShape, Modifier.size(size), enabled, color, contentColor, onTap = onTap) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(if (size > 60.dp) 32.dp else 26.dp))
    }
}

/**
 * The D-pad ring with OK in the middle. Each arrow's touch area is a band along its side of the ring;
 * arrows repeat while held, holding OK long-presses it. OK is the one solid ember key; it drops to the
 * tint while the connection is lost.
 */
@Suppress("DEPRECATION") // a D-pad's left is left in every language, so not the auto-mirrored arrows
@Composable
private fun DPad(vm: RemoteViewModel, enabled: Boolean, okSolid: Boolean) {
    Box(
        Modifier
            .size(264.dp)
            .testTag("dpad")
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, raisedEdge(), CircleShape),
    ) {
        val band = 80.dp
        Arrow("Up", Icons.Filled.KeyboardArrowUp, Alignment.TopCenter, Modifier.fillMaxWidth().height(band), enabled) { vm.repeat("DPAD_UP") }
        Arrow("Down", Icons.Filled.KeyboardArrowDown, Alignment.BottomCenter, Modifier.fillMaxWidth().height(band), enabled) { vm.repeat("DPAD_DOWN") }
        Arrow("Left", Icons.Filled.KeyboardArrowLeft, AbsoluteAlignment.CenterLeft, Modifier.fillMaxHeight(0.4f).width(band), enabled) { vm.repeat("DPAD_LEFT") }
        Arrow("Right", Icons.Filled.KeyboardArrowRight, AbsoluteAlignment.CenterRight, Modifier.fillMaxHeight(0.4f).width(band), enabled) { vm.repeat("DPAD_RIGHT") }
        RemoteKey(
            "OK", CircleShape, Modifier.align(Alignment.Center).size(104.dp), enabled,
            color = if (okSolid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (okSolid) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
            raised = false,
            onTap = { vm.key("DPAD_CENTER") },
            onLongStart = { vm.key("DPAD_CENTER", Direction.START_LONG) },
            onLongEnd = { vm.key("DPAD_CENTER", Direction.END_LONG) },
        ) {
            Text("OK", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun BoxScope.Arrow(label: String, icon: ImageVector, alignment: Alignment, area: Modifier, enabled: Boolean, onHoldTick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .align(alignment)
            .then(area)
            .testTag("key-$label")
            .background(if (pressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f) else Color.Transparent)
            .remoteKey(label, interaction, enabled, onHoldTick = onHoldTick),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

/** Volume down, mute and up as one rocker. Volume may go over HDMI-CEC, so no level is shown. */
@Composable
private fun VolumeRocker(vm: RemoteViewModel, enabled: Boolean) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, raisedEdge(), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VolumeSegment("Volume down", "Down", Icons.Filled.Remove, enabled, onHoldTick = { vm.repeat("VOLUME_DOWN") })
        Hairline()
        VolumeSegment("Mute", "Mute", Icons.AutoMirrored.Filled.VolumeOff, enabled, onTap = { vm.key("VOLUME_MUTE") })
        Hairline()
        VolumeSegment("Volume up", "Up", Icons.Filled.Add, enabled, onHoldTick = { vm.repeat("VOLUME_UP") })
    }
}

@Composable
private fun Hairline() = Box(Modifier.width(1.dp).height(40.dp).background(MaterialTheme.colorScheme.outlineVariant))

@Composable
private fun RowScope.VolumeSegment(
    label: String,
    caption: String,
    icon: ImageVector,
    enabled: Boolean,
    onTap: (() -> Unit)? = null,
    onHoldTick: (() -> Unit)? = null,
) {
    RemoteKey(
        label, RoundedCornerShape(0.dp), Modifier.weight(1f).fillMaxHeight(), enabled,
        color = Color.Transparent, raised = false, onTap = onTap, onHoldTick = onHoldTick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One glyph for play/pause: the TV doesn't say whether anything is playing, so it never toggles. */
private val PlayPause: ImageVector = ImageVector.Builder("PlayPause", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(3f, 6f); lineTo(3f, 18f); lineTo(12f, 12f); close()
        moveTo(14f, 6f); lineTo(17f, 6f); lineTo(17f, 18f); lineTo(14f, 18f); close()
        moveTo(19f, 6f); lineTo(22f, 6f); lineTo(22f, 18f); lineTo(19f, 18f); close()
    }
}.build()

/**
 * Press handling shared by every key, with haptics:
 * - [onTap]: a short press, sent on release.
 * - [onHoldTick]: instead of [onTap], sent at once on press and repeated while held (arrows, volume).
 * - [onLongStart] / [onLongEnd]: a hold past [LONG_PRESS_MS] sends these instead of [onTap].
 */
@Composable
private fun Modifier.remoteKey(
    label: String,
    interaction: MutableInteractionSource,
    enabled: Boolean,
    onTap: (() -> Unit)? = null,
    onHoldTick: (() -> Unit)? = null,
    onLongStart: (() -> Unit)? = null,
    onLongEnd: (() -> Unit)? = null,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val tick by rememberUpdatedState(onHoldTick)
    val longStart by rememberUpdatedState(onLongStart)
    val longEnd by rememberUpdatedState(onLongEnd)
    return this
        .semantics {
            contentDescription = label
            role = Role.Button
            if (!enabled) disabled()
            onClick { if (enabled) (tap ?: tick)?.invoke(); enabled }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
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

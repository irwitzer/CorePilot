package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private fun CodecIssue.message() = when (this) {
    CodecIssue.PROFILE -> tr("A2DP-Dienst nicht verfügbar", "A2DP service unavailable")

    CodecIssue.UNLINKED -> tr("Keine A2DP-Verbindung", "No A2DP connection")

    CodecIssue.LE -> tr("LE Audio · A2DP nicht aktiv", "LE Audio · A2DP inactive")

    CodecIssue.PERMISSION -> tr("Berechtigung für Geräte in der Nähe fehlt", "Nearby devices permission required")

    CodecIssue.DENIED -> tr(
        "Zugriff verweigert. Android-Berechtigungen und Gerätezuordnung prüfen.",
        "Access denied. Check Android permissions and device association.",
    )

    CodecIssue.BLOCKED -> tr("Codec-Status nicht zugänglich", "Codec status inaccessible")

    CodecIssue.EMPTY -> tr("Android liefert keinen Codec-Status", "Android returned no codec status")
}

@Composable
internal fun AudioCodec(address: String, compact: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    if (Build.VERSION.SDK_INT < 33) {
        var open by remember(address) { mutableStateOf(false) }
        CodecDisplay(address, compact, CodecReading(issue = CodecIssue.BLOCKED), open, { open = it })
        return
    }
    if (!state.isAtLeast(Lifecycle.State.STARTED)) return
    var generation by remember(address) { mutableStateOf(0) }
    var playback by remember(address) { mutableStateOf(0) }
    DisposableEffect(address) {
        val filter = IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED).apply {
            addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        // Invalidate pending requests even if the same address reconnects between two polls.
        val receiver = object : BroadcastReceiver() {
            @android.annotation.SuppressLint("MissingPermission")
            override fun onReceive(context: Context, intent: Intent) {
                val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                if (device != null && runCatching { device.address }.getOrNull() != address) return
                if (intent.action == BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED) playback++ else generation++
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    key(address, generation) {
        CodecPanel(context, address, compact, playback)
    }
}

@RequiresApi(33)
@Composable
private fun CodecPanel(context: Context, address: String, compact: Boolean, playback: Int) {
    var access by remember { mutableStateOf<CodecAccess?>(null) }
    var reading by remember { mutableStateOf(CodecReading()) }
    var details by remember { mutableStateOf(false) }
    var request by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var result by remember { mutableStateOf<CodecChange?>(null) }
    val lab = pilotPreferences().experiment(LAB_CODEC)
    LaunchedEffect(address) {
        val permission = android.Manifest.permission.BLUETOOTH_CONNECT
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            reading = CodecReading(issue = CodecIssue.PERMISSION)
            return@LaunchedEffect
        }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            reading = CodecReading(issue = CodecIssue.PROFILE)
            return@LaunchedEffect
        }
        adapter.a2dp(context).catch { emit(null) }.onEmpty { emit(null) }.collectLatest { proxy ->
            access = null
            request = null
            result = null
            reading = CodecReading(issue = CodecIssue.PROFILE.takeIf { proxy == null })
            if (proxy == null) return@collectLatest
            access = CodecAccess(proxy, address, context)
        }
    }
    // Read on connect, route/playback changes and detail expansion. A delayed
    // retry covers initial negotiation. Only the live details keep refreshing.
    LaunchedEffect(access, details, playback, LocalOutput.current, request) {
        val session = access ?: return@LaunchedEffect
        if (request != null) return@LaunchedEffect
        var first = true
        while (isActive) {
            val next = session.read()
            if (request != null) return@LaunchedEffect
            if (next.active != reading.active) result = null
            reading = next
            if (next.issue == CodecIssue.BLOCKED || next.issue == CodecIssue.DENIED) return@LaunchedEffect
            if (!first && !details) return@LaunchedEffect
            delay(if (first) 1200 else 5000)
            first = false
        }
    }
    LaunchedEffect(request, access) {
        val (from, target) = request ?: return@LaunchedEffect
        val session = access ?: return@LaunchedEffect
        result = try {
            session.change(from, target)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CodecChange.REJECTED
        }
        reading = session.read()
        request = null
    }
    LaunchedEffect(result) {
        if (result != null) {
            delay(3500)
            result = null
        }
    }
    CodecDisplay(address, compact, reading, details, { details = it }, lab, request?.second, result) { target ->
        val active = reading.active
        if (active != null && request == null && lab && access != null && target in reading.alternatives) {
            result = null
            request = active to target
        }
    }
}

@Composable
private fun CodecDisplay(
    address: String,
    compact: Boolean,
    reading: CodecReading,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    lab: Boolean = false,
    pending: Int? = null,
    result: CodecChange? = null,
    select: (Int) -> Unit = {},
) {
    val active = reading.active?.let(reading::label)
    val title = tr("Bluetooth-Codec", "Bluetooth codec")
    if (compact) {
        Box(
            Modifier.fillMaxWidth().height(48.dp).testTag("codec-button")
                .semantics { contentDescription = title }.clickable { onOpen(true) },
            contentAlignment = Alignment.Center,
        ) {
            Text(active ?: "–", color = ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        CodecAction(active, lab && reading.alternatives.isNotEmpty()) { onOpen(true) }
    }
    if (open) {
        val context = LocalContext.current
        val profiles = LocalProfiles.current.connected(address)
        val supported by produceState(emptySet<java.util.UUID>(), address, profiles) {
            value = withContext(Dispatchers.IO) { cachedServices(context, address) }
        }
        CodecDialog(
            reading,
            profileLabels(profiles, supported),
            lab,
            pending,
            result,
            select,
            close = { onOpen(false) },
        )
    }
}

@Composable
internal fun CodecDialog(
    reading: CodecReading,
    profiles: List<ProfileLabel>,
    lab: Boolean,
    pending: Int?,
    result: CodecChange?,
    select: (Int) -> Unit,
    close: () -> Unit,
) {
    Dialog(onDismissRequest = close) {
        Surface(shape = RoundedCornerShape(26.dp), color = paper) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(tr("Bluetooth-Codec", "Bluetooth codec"), fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                if (reading.choices.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        reading.choices.forEach { id ->
                            val current = id == reading.active
                            val enabled = lab && pending == null && id in reading.alternatives
                            FilterChip(
                                selected = current,
                                enabled = enabled || current,
                                onClick = { if (enabled) select(id) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = blue,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                label = {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(reading.label(id), Modifier.alpha(if (pending == id) 0f else 1f))
                                        if (pending == id) {
                                            CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                                        }
                                    }
                                },
                            )
                        }
                    }
                } else {
                    Text(reading.issue?.message() ?: tr("Codec wird gelesen …", "Reading codec …"), color = dim)
                }
                if (profiles.isNotEmpty()) {
                    Text(
                        buildAnnotatedString {
                            profiles.forEachIndexed { index, profile ->
                                if (index > 0) append(" | ")
                                withStyle(
                                    if (profile.connected) {
                                        SpanStyle(color = blue, fontWeight = FontWeight.Bold)
                                    } else {
                                        SpanStyle(color = ink)
                                    },
                                ) { append(profile.name) }
                            }
                        },
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                    )
                }
                val error = when (result) {
                    null, CodecChange.CONFIRMED -> null
                    CodecChange.STALE -> tr("Verbindung geändert", "Connection changed")
                    CodecChange.TIMEOUT -> tr("Keine Bestätigung", "Timed out")
                    CodecChange.UNAVAILABLE -> tr("Status nicht mehr lesbar", "Status unavailable")
                    CodecChange.REJECTED -> tr("Wechsel nicht zugelassen", "Switch denied")
                    CodecChange.REVERTED -> tr("Codec zurückgewechselt", "Codec reverted")
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
internal fun CodecAction(active: String?, editable: Boolean, open: () -> Unit) {
    val action = if (editable) tr("Ändern", "Change") else tr("Details", "Details")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = action, onClick = open)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph("bt", blue, 21)
        Column(Modifier.weight(1f)) {
            Text(tr("Bluetooth-Codec", "Bluetooth codec"), color = dim, fontSize = 13.sp)
            Text(active ?: "–", color = ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        Row(
            Modifier.background(tint, RoundedCornerShape(24.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(action, color = blue, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Glyph("next", blue, 16)
        }
    }
}

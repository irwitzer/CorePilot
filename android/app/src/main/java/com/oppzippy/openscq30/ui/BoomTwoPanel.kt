package com.oppzippy.openscq30.ui

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.ZonedDateTime
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun BoomTwoPanel(address: String, live: Boolean, onReading: (BoomReading?) -> Unit = {}) {
    val prefs = pilotPreferences()
    val cards = remember(address) { DashboardLayout.read(prefs, address).visible(boomCards) }
    val context = LocalContext.current
    val actions = LocalBluetooth.current
    val speaker = remember(address) { BoomTwo(context, address) }
    var reading by remember(address) { mutableStateOf<BoomReading?>(null) }
    LaunchedEffect(address, reading) { onReading(reading) }
    var preset by remember(address) { mutableStateOf<Int?>(null) }
    var busy by remember(address) { mutableStateOf(true) }
    var refresh by remember(address) { mutableStateOf(0) }
    var powerRequest by remember(address) { mutableStateOf<Boolean?>(null) }
    var eqRequest by remember(address) { mutableStateOf<Int?>(null) }
    var alarm by remember(address) { mutableStateOf<SpeakerAlarm?>(null) }
    var change by remember(address) { mutableStateOf<Pair<SpeakerAlarm, SpeakerAlarm>?>(null) }
    var warning by remember(address) { mutableStateOf<String?>(null) }
    var picking by remember(address, live) { mutableStateOf(false) }
    var preview by remember(address) { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val wake = remember(address) { BoomWake(context.applicationContext, address) }
    var music by remember(address) { mutableStateOf(wake.at > 0) }
    val musicError = tr(
        "Musikwecker nicht eingerichtet. Der Wecker der Box bleibt aktiv.",
        "Music alarm unavailable. The speaker alarm is still set.",
    )
    fun applyMusic(value: SpeakerAlarm) {
        if (value.at == 0L || !music) {
            wake.cancel()
            music = false
        } else if (!wake.schedule(value.at, value.mask, value.index)) {
            music = false
            warning = musicError
        }
    }
    DisposableEffect(owner, address, live) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) preview?.complete(Unit)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            preview?.complete(Unit)
        }
    }
    LaunchedEffect(address, live, refresh) {
        busy = true
        val power = powerRequest
        val eq = eqRequest
        powerRequest = null
        eqRequest = null
        val edit = change
        change = null
        warning = null
        if (edit != null && live) {
            if (edit.second.at == 0L) wake.cancel()
            alarm = speaker.alarm(edit.second, edit.first)
            alarm?.let { applyMusic(it) }
            if (alarm == null) {
                warning = tr(
                    "Änderung nicht bestätigt. Bitte Wecker prüfen und aktualisieren.",
                    "Change unconfirmed. Check and refresh the alarm.",
                )
                alarm = speaker.alarm()
            }
            busy = false
            return@LaunchedEffect
        }
        if (eq == null) {
            if (power != null) reading = null
            reading = speaker.changePower(power)
            if (power == true && reading?.awake == true) actions.requestMedia(address)
        }
        preset = if (live && reading?.awake != false) speaker.preset(eq) else null
        alarm = if (preset != null) speaker.alarm() else null
        alarm?.let {
            if (wake.at != 0L && !BoomAlarm.matches(it.at, wake.at)) {
                wake.cancel()
                music = false
            }
        }
        busy = false
    }
    LaunchedEffect(address, alarm, live) {
        val at = alarm?.at ?: return@LaunchedEffect
        if (at > 0 && live) {
            delay((at - System.currentTimeMillis()).coerceAtLeast(0) + 1000)
            if (!busy) refresh++
        }
    }
    val current = alarm
    val locked = busy || preview != null
    var frequency by remember(address, current) { mutableStateOf(current?.mask ?: 0) }
    var level by remember(address, current) { mutableStateOf((current?.volume ?: 1).coerceAtLeast(1)) }
    fun schedule(hour: Int, minute: Int) {
        if (current == null || locked) return
        val now = ZonedDateTime.now()
        val at = runCatching { BoomAlarm.next(now, hour, minute, frequency) }.getOrNull()
        if (at == null || at - System.currentTimeMillis() < 65000L) {
            warning = tr("Bitte mindestens zwei Minuten Vorlauf wählen.", "Allow at least two minutes.")
            return
        }
        val index = if (frequency == 31) java.time.Instant.ofEpochMilli(at).atZone(now.zone).dayOfWeek.value - 1 else 0
        change = current to SpeakerAlarm(at, frequency, index, level)
        refresh++
    }
    if (picking && current != null) {
        androidx.compose.runtime.DisposableEffect(address, current) {
            val now = ZonedDateTime.now()
            val initial = if (current.at == 0L) {
                now.withHour(7).withMinute(0)
            } else {
                java.time.Instant.ofEpochMilli(current.at).atZone(now.zone)
            }
            val dialog = TimePickerDialog(
                context,
                { _, hour, minute ->
                    schedule(hour, minute)
                },
                initial.hour,
                initial.minute,
                DateFormat.is24HourFormat(context),
            )
            dialog.setOnDismissListener { picking = false }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }
    val state = reading
    val alarmCard: @Composable () -> Unit = {
        if (live && state?.awake != false) {
            Block {
                Text(tr("Wecker", "Alarm"), fontWeight = FontWeight.Bold)
                if (current != null) {
                    val active = current.at > 0
                    val date = Date(current.at)
                    val modes = mapOf(
                        0 to tr("Einmal", "Once"),
                        127 to tr("Täglich", "Daily"),
                        31 to tr("Mo–Fr", "Mon–Fri"),
                    )
                    Text(
                        if (active) {
                            DateFormat.getDateFormat(context).format(date) + " · " +
                                DateFormat.getTimeFormat(context).format(date) + " · " +
                                (modes[current.mask] ?: tr("Andere Tage", "Other days"))
                        } else {
                            tr("Aus", "Off")
                        },
                        color = if (active) mint else dim,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        modes.forEach { (id, name) ->
                            FilterChip(
                                selected = id == frequency,
                                enabled = !locked,
                                onClick = { frequency = id },
                                label = { Text(name) },
                            )
                        }
                    }
                    if (android.os.Build.VERSION.SDK_INT >= 28) {
                        FilterChip(
                            selected = music,
                            enabled = !locked,
                            onClick = {
                                if (!music && !wake.allowed()) {
                                    val settings = android.content.Intent(
                                        android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        android.net.Uri.parse("package:" + context.packageName),
                                    )
                                    runCatching { context.startActivity(settings) }
                                    warning = tr(
                                        "Wecker & Erinnerungen erlauben, dann Musikwecker erneut antippen.",
                                        "Allow alarms and reminders, then tap Music alarm again.",
                                    )
                                } else if (!music &&
                                    !context.getSystemService(
                                        android.app.NotificationManager::class.java,
                                    ).areNotificationsEnabled()
                                ) {
                                    val settings = android.content.Intent(
                                        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                                    )
                                        .putExtra(
                                            android.provider.Settings.EXTRA_APP_PACKAGE,
                                            context.packageName,
                                        )
                                    runCatching { context.startActivity(settings) }
                                    warning = tr(
                                        "Für die Stopptaste Benachrichtigungen erlauben und erneut antippen.",
                                        "Allow notifications for the stop button and tap again.",
                                    )
                                } else {
                                    warning = null
                                    music = !music
                                    if (active) applyMusic(current)
                                }
                            },
                            label = {
                                Text(
                                    if (music) {
                                        tr(
                                            "Musikwecker · Ein",
                                            "Music alarm · On",
                                        )
                                    } else {
                                        tr("Musikwecker · Aus", "Music alarm · Off")
                                    },
                                )
                            },
                        )
                        if (music) {
                            Text(
                                tr(
                                    "Letzten Player über diese BOOM 2 starten. Stopp über die Benachrichtigung. Nur auf einem Gerät aktivieren.",
                                    "Resume the last player on this BOOM 2. Stop from the notification. Enable on one device only.",
                                ),
                                color = dim,
                            )
                        }
                    }
                    Text(tr("Wecklautstärke", "Alarm volume") + " · $level / 31")
                    Slider(
                        value = level.toFloat(),
                        valueRange = 1f..31f,
                        steps = 29,
                        enabled = !locked,
                        onValueChange = { level = it.roundToInt() },
                    )
                    Text(
                        tr(
                            "Die Vorschau startet den letzten Player für bis zu 6 Sekunden. Ohne Musik kann die Box ihren eigenen Ton abspielen.",
                            "Preview starts the last player for up to 6 seconds. Without music the speaker may play its own alarm tone.",
                        ),
                        color = dim,
                    )
                    val running = preview
                    TextButton(
                        enabled = !busy && (running != null || level > 0),
                        onClick = {
                            if (running != null) {
                                running.complete(Unit)
                            } else if (preview == null) {
                                val stop = CompletableDeferred<Unit>()
                                preview = stop
                                warning = null
                                scope.launch {
                                    try {
                                        // Disposal signals stop. Let the serial session pause and restore the level before closing.
                                        val played = kotlinx.coroutines.withContext(
                                            kotlinx.coroutines.NonCancellable,
                                        ) {
                                            speaker.preview(level, stop)
                                        }
                                        if (played != true) {
                                            warning = tr(
                                                "Vorschau nicht bestätigt. Wiedergabe und Lautstärke prüfen.",
                                                "Preview unconfirmed. Check playback and volume.",
                                            )
                                        }
                                    } finally {
                                        preview = null
                                    }
                                }
                            }
                        },
                    ) {
                        Text(if (running == null) tr("Vorschau", "Preview") else tr("Stopp", "Stop"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !locked && frequency in modes && level > 0, onClick = {
                            picking = true
                        }) {
                            Text(
                                if (active) {
                                    tr(
                                        "Zeit ändern",
                                        "Edit time",
                                    )
                                } else {
                                    tr("Wecker stellen", "Set alarm")
                                },
                            )
                        }
                        if (active) {
                            TextButton(enabled = !locked, onClick = {
                                change = current to current.copy(at = 0L, mask = 0, index = 0)
                                refresh++
                            }) { Text(tr("Deaktivieren", "Disable")) }
                        }
                    }
                    if (active && (level != current.volume || frequency != current.mask)) {
                        Button(enabled = !locked && frequency in modes && level > 0, onClick = {
                            if (frequency != current.mask) {
                                val local = date.toInstant().atZone(java.time.ZoneId.systemDefault())
                                schedule(local.hour, local.minute)
                            } else {
                                change = current to current.copy(volume = level)
                                refresh++
                            }
                        }) { Text(tr("Änderungen speichern", "Save changes")) }
                    }
                } else if (!busy && warning == null) {
                    Text(tr("Wecker nicht verfügbar.", "Alarm unavailable."), color = dim)
                }
                warning?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
            }
        }
    }
    for (card in cards) {
        androidx.compose.runtime.key(card) {
            when (card) {
                CardId.SPEAKER -> Block {
                    Text(tr("Lautsprecher", "Speaker"), fontWeight = FontWeight.Bold)
                    if (state != null) {
                        Text(
                            listOfNotNull(
                                when (state.awake) {
                                    true -> tr("Eingeschaltet", "On")
                                    false -> "Standby"
                                },
                                state.firmware?.let { "Firmware $it" },
                            ).joinToString(" · "),
                            color = dim,
                        )
                    }
                    if (busy) {
                        Text(tr("Status wird geprüft …", "Checking status …"), color = mint)
                    } else if (state == null) {
                        Text(
                            tr(
                                "Fernstart nicht erreichbar. Box einschalten und Bluetooth-Bereitschaft prüfen.",
                                "Remote power unavailable. Turn on the speaker and check Bluetooth standby.",
                            ),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state != null) {
                            Button(enabled = !locked, onClick = {
                                powerRequest = !state.awake
                                refresh++
                            }) {
                                Text(if (state.awake) tr("Ausschalten", "Power off") else tr("Einschalten", "Power on"))
                            }
                        }
                        TextButton(enabled = !locked, onClick = { refresh++ }) { Text(tr("Aktualisieren", "Refresh")) }
                    }
                }

                CardId.SOUND_PROFILE -> if (live && state?.awake != false) {
                    Block {
                        Text(tr("Klangprofil", "Sound profile"), fontWeight = FontWeight.Bold)
                        if (preset != null) {
                            val names =
                                listOf(
                                    "Signature",
                                    tr("Podcast / Gesang", "Podcast / Vocals"),
                                    tr("Intim", "Intimate"),
                                    tr("Bassverstärkung", "Bass boost"),
                                )
                            for (start in listOf(0, 2)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (index in start..start + 1) {
                                        FilterChip(selected = index == preset, enabled = !locked, onClick = {
                                            eqRequest = index
                                            refresh++
                                        }, label = { Text(names[index]) }, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else if (!busy) {
                            Text(
                                tr(
                                    "Klangprofil nicht bestätigt. Andere Steuer-App schließen und aktualisieren.",
                                    "Sound profile unconfirmed. Close other control apps and refresh.",
                                ),
                                color = dim,
                            )
                        }
                    }
                }

                CardId.ALARM -> alarmCard()

                else -> Unit
            }
        }
    }
}

package com.oppzippy.openscq30.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.features.soundcoredevice.service.NOISE
import com.oppzippy.openscq30.features.soundcoredevice.service.PEERS
import com.oppzippy.openscq30.features.soundcoredevice.service.createQuickChannels
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.CorePilotTile
import com.oppzippy.openscq30.ui.OutputTile
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.Strip
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.tr

@Composable
internal fun QuickSettings(background: Boolean, permanent: Boolean, update: (Boolean) -> Unit) {
    com.oppzippy.openscq30.ui.LabSettings()
    val context = LocalContext.current
    val prefs = pilotPreferences()
    val system = context.getSystemService(NotificationManager::class.java)
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        if (refresh >
            0
        ) {
            context.sendBroadcast(Intent(DeviceService.ACTION_SEND_NOTIFICATION).setPackage(context.packageName))
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    LifecycleResumeEffect(Unit) {
        DeviceService.channel(context)
        createQuickChannels(context)
        refresh++
        onPauseOrDispose { }
    }
    Block {
        Text(tr("Audioausgabe-Dialog", "Audio output dialog"), fontWeight = FontWeight.Bold)
        var custom by remember { mutableStateOf(prefs.getBoolean("custom-output", false)) }
        Strip(listOf("Android", context.getString(R.string.output_tile)), if (custom) 1 else 0) {
            custom = it == 1
            prefs.edit().putBoolean("custom-output", custom).apply()
        }
        Text(
            tr(
                "OwlOut zeigt nur direkt wählbare Ausgaben. Sonst öffnet sich sofort die Android-Auswahl. Das gilt auch für die Kachel.",
                "If OwlOut cannot switch directly, the Android picker opens instead. This also applies to the tile.",
            ),
            color = dim,
        )
    }
    Block {
        Text(tr("Schnellzugriff", "Quick access"), fontWeight = FontWeight.Bold)
        if (Build.VERSION.SDK_INT >= 33) {
            fun addTile(component: Class<*>, label: String, icon: Int) {
                context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(context, component),
                    label,
                    Icon.createWithResource(context, icon),
                    context.mainExecutor,
                ) { result ->
                    val text = when (result) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> tr("Kachel hinzugefügt", "Tile added")

                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> tr(
                            "Kachel bereits vorhanden",
                            "Tile already added",
                        )

                        else -> tr("Über die Schnelleinstellungen hinzufügen", "Add via Quick Settings")
                    }
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
            }
            ActionRow("plus", tr("Multipoint-Kachel hinzufügen", "Add Multipoint tile")) {
                addTile(CorePilotTile::class.java, "OwlSwitch", R.drawable.tile_owl_switch)
            }
            ActionRow("plus", tr("OwlOut-Kachel hinzufügen", "Add OwlOut tile")) {
                addTile(OutputTile::class.java, context.getString(R.string.output_tile), R.drawable.output_speaker)
            }
        }
        Text(
            tr(
                "Über „Bearbeiten“ in den Android-Schnelleinstellungen kannst du OwlSwitch und OwlOut platzieren.",
                "Use Edit in Android Quick Settings to place OwlSwitch and OwlOut.",
            ),
            color = dim,
        )
    }
    Block {
        Text(tr("Benachrichtigungen", "Notifications"), fontWeight = FontWeight.Bold)
        for ((key, title) in listOf(
            PEERS to tr("Multipoint-Schnellwechsel", "Multipoint switching"),
            NOISE to tr("Geräuschsteuerung", "Noise control"),
            "permanent" to tr("Permanente Verbindungsanzeige", "Persistent connection status"),
        )) {
            var enabled by remember(key, permanent) { mutableStateOf(prefs.getBoolean(key, false)) }
            val channel = if (key == "permanent") DeviceService.persistentId(context) else key
            val allowed = remember(refresh, channel) {
                system.areNotificationsEnabled() &&
                    system.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
            }
            if (background && key == "permanent") {
                Text(title, fontWeight = FontWeight.Bold)
                Text(
                    tr(
                        "Für den Hintergrunddienst erforderlich. Über Android ausblendbar.",
                        "Required for the background service. Hide it in Android.",
                    ),
                    color = dim,
                )
            } else {
                PilotToggle(title, enabled) {
                    enabled = it
                    prefs.edit().putBoolean(key, it).apply()
                    if (key == "permanent") update(it)
                    if (it && Build.VERSION.SDK_INT >= 33 && !system.areNotificationsEnabled()) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            ActionRow(
                "bell",
                tr("Android-Kategorie", "Android category"),
                if (allowed) tr("Erlaubt", "Allowed") else tr("Blockiert", "Blocked"),
            ) {
                context.startActivity(
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .putExtra(Settings.EXTRA_CHANNEL_ID, channel),
                )
            }
        }
        Text(
            tr(
                "Schnellaktionen erscheinen nur bei aktiver Steuerung und passenden Gerätefunktionen.",
                "Quick actions require active controls and supported device features.",
            ),
            color = dim,
        )
    }
}

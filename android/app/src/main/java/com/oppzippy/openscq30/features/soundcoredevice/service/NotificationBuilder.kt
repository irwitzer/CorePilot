package com.oppzippy.openscq30.features.soundcoredevice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import com.oppzippy.openscq30.MainActivity
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.SettingIdValuePair
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.toValue
import com.oppzippy.openscq30.ui.QuickActivity
import com.oppzippy.openscq30.ui.QuickSources
import com.oppzippy.openscq30.ui.SwitchResult
import com.oppzippy.openscq30.ui.base
import com.oppzippy.openscq30.ui.identifyHost
import com.oppzippy.openscq30.ui.noise
import com.oppzippy.openscq30.ui.noiseChoices
import com.oppzippy.openscq30.ui.noiseLabel
import com.oppzippy.openscq30.ui.quickSlots
import com.oppzippy.openscq30.ui.quickSwitch
import com.oppzippy.openscq30.ui.sources
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

internal const val PEERS = "corepilot.peers"
internal const val NOISE = "corepilot.noise"
internal const val QUICK_ACTION = "com.oppzippy.openscq30.QUICK"
internal const val PEER_ID = 2181
internal const val NOISE_ID = 2182

internal fun createQuickChannels(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    for ((id, title) in listOf(
        PEERS to tr("Multipoint-Schnellwechsel", "Multipoint switching"),
        NOISE to tr("Geräuschsteuerung", "Noise control"),
    )) {
        manager.createNotificationChannel(
            NotificationChannel(id, title, NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }
}

@ServiceScoped
class NotificationBuilder @Inject constructor(private val context: Service) {
    private val system = context.getSystemService(NotificationManager::class.java)
    private val prefs = context.getSharedPreferences("pilot", 0)
    private val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    @android.annotation.SuppressLint("MissingPermission")
    private fun localPeer(manager: DeviceConnectionManager, state: QuickSources): String? {
        if (manager.demo) {
            return state.rawNames.entries.singleOrNull { it.value == "Phone" }?.key
                ?: state.active.firstOrNull()
        }
        val key = "local-source-${manager.address}"
        val cached = prefs.getString(key, null)
        if (cached != null && cached in state.active) return cached
        val names = setOfNotNull(
            runCatching {
                context.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter?.name
            }.getOrNull(),
            android.provider.Settings.Global.getString(context.contentResolver, "device_name"),
        )
        val found = identifyHost(state.active, state.rawNames, names)
        if (found != null && cached != found) prefs.edit().putString(key, found).apply()
        return found
    }

    private fun base(channel: String, title: String) = Notification.Builder(context, channel)
        .setSmallIcon(R.drawable.pilot_owl_small)
        .setContentTitle(title).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentIntent(PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), flags))

    fun minimal(): Notification = base(
        DeviceService.persistentId(context),
        tr("OwlSwitch läuft im Hintergrund", "OwlSwitch is running in the background"),
    ).build()

    fun clear() {
        system.cancel(PEER_ID)
        system.cancel(NOISE_ID)
    }

    private fun action(
        manager: DeviceConnectionManager,
        channel: String,
        id: String,
        label: String,
        state: QuickSources? = null,
    ): Notification.Action {
        val ask = state?.ambiguous == true && id !in state.active
        val intent = if (ask) {
            Intent(context, QuickActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(QUICK_ACTION).setPackage(context.packageName)
        }
        intent.putExtra("session", manager.sessionId).putExtra("kind", channel).putExtra("target", id)
            .putExtra("expected", state?.active?.toTypedArray()).putExtra("keep", state?.keep)
        // Each rendered action has its own identity so a stale tap cannot be redirected.
        val key = listOf(manager.sessionId, channel, id, state?.active, state?.keep).hashCode()
        val pending = if (ask) {
            PendingIntent.getActivity(context, key, intent, flags)
        } else {
            PendingIntent.getBroadcast(context, key, intent, flags)
        }
        return Notification.Action.Builder(null, label, pending).apply {
            if (Build.VERSION.SDK_INT >= 31) setAuthenticationRequired(true)
        }.build()
    }

    fun refresh(manager: DeviceConnectionManager) {
        val name = prefs.getString("name-${manager.address}", null)
            ?: com.oppzippy.openscq30.ui.deviceselection.systemAlias(context, manager.address)
            ?: translateDeviceModel(manager.device.model()).removePrefix("Soundcore ")
        val state = if (prefs.getBoolean(PEERS, false)) manager.sources(prefs) else null
        val local = state?.let { localPeer(manager, it) }
        // If identification is ambiguous, never offer our own link or risk
        // dropping another active source. Disconnected destinations remain safe.
        val slots = if (state == null) {
            emptyList()
        } else {
            quickSlots(
                if (local == null) state.targets else state.order,
                local,
            )
        }
        if (state == null || slots.isEmpty()) {
            system.cancel(PEER_ID)
        } else {
            val buttons = slots.map { id ->
                val label = state.names.getValue(id)
                val icon = com.oppzippy.openscq30.ui.sourceIcon(
                    label,
                    com.oppzippy.openscq30.ui.SourceBook(prefs, manager.demo).icon(id),
                )
                QuickButton(action(manager, PEERS, id, label, state), icon, id in state.active)
            }
            val status = multipointStatus(slots, state.active, state.names)
            val note = base(PEERS, "$name • $status").controls(context, name, "Multipoint", buttons)
            system.notify(PEER_ID, note)
        }
        val mode = if (prefs.getBoolean(NOISE, false)) manager.noise() else null
        if (mode == null) {
            system.cancel(NOISE_ID)
        } else {
            val buttons = noiseChoices.zip(listOf("clear", "anc", "normal")) { choice, icon ->
                QuickButton(action(manager, NOISE, choice, noiseLabel(choice)), icon, choice == mode)
            }
            val note = base(NOISE, "$name • " + noiseLabel(mode)).controls(context, name, "ANC", buttons)
            system.notify(NOISE_ID, note)
        }
    }

    suspend fun perform(manager: DeviceConnectionManager, intent: Intent): Boolean {
        if (manager.sessionId != intent.getStringExtra("session")) return false
        if (context.getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked) return false
        val id = intent.getStringExtra("target") ?: return false
        val kind = intent.getStringExtra("kind") ?: return false
        if (!prefs.getBoolean(kind, false)) return false
        return when (kind) {
            NOISE -> {
                if (id !in noiseChoices || manager.noise() == null) return false
                manager.device.setSettingValues(listOf(SettingIdValuePair("ambientSoundMode", id.toValue())))
                true
            }

            PEERS -> manager.quickSwitch(
                prefs,
                id,
                intent.getStringArrayExtra("expected")?.toList()
                    ?: return false,
                intent.getStringExtra("keep"),
            ) == SwitchResult.CONNECTED

            else -> false
        }
    }
}

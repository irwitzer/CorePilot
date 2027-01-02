package com.oppzippy.openscq30.ui

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.core.content.edit
import com.oppzippy.openscq30.MainActivity
import com.oppzippy.openscq30.ui.deviceselection.isOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val CHANNEL = "boom-wake"
private const val NOTICE = 396
private const val WINDOW = 55_000L

// One local music appointment per speaker. The speaker itself owns the fallback alarm.
internal class BoomWake(private val context: Context, private val address: String) {
    private val prefs = context.getSharedPreferences(CHANNEL, 0)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    val at get() = prefs.getLong(address, 0)
    fun allowed() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    private fun pending(time: Long) = PendingIntent.getForegroundService(
        context,
        0,
        Intent(context, BoomWakeService::class.java).apply {
            data = Uri.fromParts("boom", address, null)
            putExtra("time", time)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun cancel() {
        alarms.cancel(pending(0))
        prefs.edit {
            remove(address)
            remove("$address-mask")
            remove("$address-day")
        }
    }

    fun schedule(time: Long, mask: Int, index: Int): Boolean {
        cancel()
        if (time <= System.currentTimeMillis() || !allowed()) return false
        val show = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return runCatching {
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(time, show), pending(time))
            prefs.edit {
                putLong(address, time)
                putInt("$address-mask", mask)
                putInt("$address-day", index)
            }
        }.isSuccess
    }

    fun advance(now: Long) {
        val next = BoomAlarm.following(at, prefs.getInt("$address-mask", 0), prefs.getInt("$address-day", 0), now)
        if (next == null) cancel() else schedule(next.first, prefs.getInt("$address-mask", 0), next.second)
    }

    fun restore() {
        val now = System.currentTimeMillis()
        if (at <= now) advance(now) else schedule(at, prefs.getInt("$address-mask", 0), prefs.getInt("$address-day", 0))
    }
}

class BoomWakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.getSharedPreferences(CHANNEL, 0).all.filterValues { it is Long }.keys.forEach {
            BoomWake(context, it).restore()
        }
    }
}

class BoomWakeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var running = false
    private var stopping = false
    override fun onBind(intent: Intent?) = null

    private fun notice(text: String): Notification {
        val action = PendingIntent.getService(
            this,
            1,
            Intent(this, BoomWakeService::class.java).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("OwlSwitch · BOOM 2")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, tr("Stopp", "Stop"), action).build())
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            stopping = true
            if (!running) stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY
        val address = intent?.data?.schemeSpecificPart
        val time = intent?.getLongExtra("time", 0) ?: 0L
        if (address == null || time <= 0L || BoomWake(this, address).at != time) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, tr("Musikwecker", "Music alarm"), NotificationManager.IMPORTANCE_LOW),
        )
        running = true
        startForeground(NOTICE, notice(tr("Warte auf den Wecker der Box", "Waiting for speaker alarm")))
        val plan = BoomWake(this, address)
        val now = System.currentTimeMillis()
        plan.advance(now)
        scope.launch {
            try {
                if (now - time in -1000L..WINDOW && notifications.areNotificationsEnabled()) play(address, time)
            } finally {
                running = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private suspend fun play(address: String, time: Long) {
        val speaker = BoomTwo(applicationContext, address)
        val audio = getSystemService(AudioManager::class.java)
        fun routed(): Boolean {
            if (audio.mode != AudioManager.MODE_NORMAL) return false
            if (Build.VERSION.SDK_INT >= 33) return audio.isOutput(address, this)
            if (Build.VERSION.SDK_INT < 28 || !audio.isBluetoothA2dpOn) return false
            return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
                .singleOrNull()?.address.equals(address, true)
        }
        val wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OwlSwitch:BOOM2")
        wake.acquire(WINDOW + 10000)
        var sent = false
        try {
            // The BOOM 2 can disconnect and reconnect A2DP while firing.
            while (!sent && !stopping && System.currentTimeMillis() - time in -1000L..WINDOW) {
                if (routed() && !audio.isMusicActive) {
                    speaker.startAlarmMusic({ !stopping && routed() && !audio.isMusicActive }) { sent = true }
                }
                if (!sent) delay(900)
            }
            if (!sent || stopping) {
                if (stopping) speaker.stopAlarmMusic(sent && routed())
                return
            }
            val playing = withTimeoutOrNull(6000) {
                while (!audio.isMusicActive && !stopping) delay(150)
                audio.isMusicActive
            } == true
            if (!playing && !stopping) return
        } finally {
            if (wake.isHeld) wake.release()
        }
        startForeground(NOTICE, notice(tr("Musikwecker läuft", "Music alarm playing")))
        while (!stopping && routed() && audio.isMusicActive) delay(500)
        speaker.stopAlarmMusic(stopping && routed() && audio.isMusicActive)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

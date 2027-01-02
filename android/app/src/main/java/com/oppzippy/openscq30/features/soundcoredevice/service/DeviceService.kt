package com.oppzippy.openscq30.features.soundcoredevice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Binder
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.Event
import com.oppzippy.openscq30.features.soundcoredevice.connectionBackends
import com.oppzippy.openscq30.lib.bindings.OpenScq30Exception
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.SettingIdValuePair
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.ui.MediaOutputs
import com.oppzippy.openscq30.ui.sourceModels
import com.oppzippy.openscq30.ui.sources
import com.oppzippy.openscq30.widget.SettingWidget
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@AndroidEntryPoint
class DeviceService : LifecycleService() {
    companion object {
        private const val TAG = "DeviceService"

        /** Intent extra for setting mac address when launching service */
        const val INTENT_EXTRA_MAC_ADDRESS = "com.oppzippy.openscq30.macAddress"

        const val NOTIFICATION_CHANNEL_ID = "com.oppzippy.openscq30.notification.DeviceServiceChannel"
        const val NOTIFICATION_ID = 1
        internal const val TAKE_CONTROL = "com.oppzippy.openscq30.takeControl"
        const val PERSISTENT = "permanentConnection"

        // A fresh install can run the demo before Nearby devices access is granted.
        internal fun canRunConnectedService(context: Context, sdk: Int = android.os.Build.VERSION.SDK_INT) =
            sdk < 31 || context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED

        internal fun startFromUi(context: Context, intent: Intent, persistent: Boolean) {
            val foreground = persistent && canRunConnectedService(context)
            intent.putExtra(PERSISTENT, foreground)
            if (foreground) context.startForegroundService(intent) else context.startService(intent)
        }

        // A channel's badge behavior cannot be changed after creation. Preserve
        // any existing user block instead of bypassing it with a fresh channel.
        fun persistentId(context: Context): String {
            val old = context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(NOTIFICATION_CHANNEL_ID)
            return if (old?.importance == NotificationManager.IMPORTANCE_NONE || old?.canShowBadge() == false) {
                NOTIFICATION_CHANNEL_ID
            } else {
                "$NOTIFICATION_CHANNEL_ID.silent"
            }
        }

        fun channel(context: Context): NotificationChannel = NotificationChannel(
            persistentId(context),
            com.oppzippy.openscq30.ui.tr("Permanente Verbindungsanzeige", "Persistent connection status"),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = com.oppzippy.openscq30.ui.tr(
                "Zeigt den Hintergrundbetrieb ohne Geräteaktionen an.",
                "Shows background activity without device actions.",
            )
            enableVibration(false)
            setShowBadge(false)
            enableLights(false)
            setSound(null, null)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(this)
        }

        private val live = MutableStateFlow<DeviceConnectionManager?>(null)
        internal val current = live.asStateFlow()

        // Shared by foreground navigation and the ACL receiver for the life of this process.
        private val held = MutableStateFlow<Map<String, DeviceConnectionManager>>(emptyMap())
        internal val sessions = held.asStateFlow()
        private var owner = java.lang.ref.WeakReference<DeviceService>(null)
        internal fun drop(address: String) {
            owner.get()?.remove(address)
        }

        internal fun keepWhenUnbound() = owner.get()?.persistent == true

        private val screens = mutableSetOf<Class<*>>()
        internal fun visible(screen: Class<*>, shown: Boolean) {
            if (shown) screens.add(screen) else screens.remove(screen)
            owner.get()?.scheduleRelease()
        }

        internal fun interaction(address: String? = current.value?.address) {
            if (address != null) owner.get()?.touch(address)
        }

        private val released = MutableStateFlow<Set<String>>(emptySet())
        internal val releasedControls = released.asStateFlow()
        internal fun releaseControls(address: String) {
            released.value = released.value + address.uppercase()
        }
        internal fun takeControls(address: String) {
            released.value = released.value - address.uppercase()
        }

        private val actionOwner = MutableStateFlow<String?>(null)
        internal val actionSession = actionOwner.asStateFlow()
        internal fun acceptsSession(id: String) = owner.get()?.actionManager(id) != null

        const val ACTION_DISCONNECT = "com.oppzippy.openscq30.broadcast.Disconnect"
        const val ACTION_SEND_NOTIFICATION = "com.oppzippy.openscq30.broadcast.SendNotification"
        const val ACTION_SET_SETTING_VALUE = "com.oppzippy.openscq30.broadcast.SetSettingValue"
        const val ACTION_UPDATE_WIDGET = "com.oppzippy.openscq30.broadcast.UPDATE_WIDGET"

        private val ACTIONS = listOf(
            ACTION_DISCONNECT,
            QUICK_ACTION,
            ACTION_SEND_NOTIFICATION,
            ACTION_SET_SETTING_VALUE,
            ACTION_UPDATE_WIDGET,
        )

        const val INTENT_EXTRA_PRESET_SLOT_INDEX = "com.oppzippy.openscq30.presetNumber"
        const val INTENT_EXTRA_SETTING_ID = "com.oppzippy.openscq30.settingId"
        const val INTENT_EXTRA_SETTING_VALUE = "com.oppzippy.openscq30.settingValue"

        private val failure = MutableStateFlow<String?>(null)
        val lastFailure = failure.asStateFlow()

        // The same address can fail twice before a bound client sees Connecting.
        private val rejected = MutableStateFlow(0L)
        internal val rejectedTakeover = rejected.asStateFlow()
        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()
    }

    @Inject
    lateinit var session: OpenScq30Session

    @Inject
    lateinit var notificationBuilder: NotificationBuilder

    val connectionStatusFlow: MutableStateFlow<ConnectionStatus> =
        MutableStateFlow(ConnectionStatus.AwaitingConnection)

    private val preferences by lazy { getSharedPreferences("pilot", 0) }
    private val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == CONTROL_TIMEOUT) {
            sessions.value.values.forEach { it.lastUse = android.os.SystemClock.elapsedRealtime() }
            scheduleRelease()
        }
        if (key == null || key == PEERS || key == NOISE || key == "permanent" ||
            key.startsWith("name-") || key.startsWith("order-") || key.startsWith("pin-") ||
            key.startsWith("hidden-") || key.startsWith("icon-") || key == "last"
        ) {
            sendNotification()
        }
    }

    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_DISCONNECT -> {
                    Log.i(TAG, "got disconnect request, initiating stop service")
                    disconnect()
                }

                QUICK_ACTION -> {
                    val manager = actionManager(intent.getStringExtra("session")) ?: return
                    touch(manager.address)
                    lifecycleScope.launch {
                        val success = try {
                            manager.writing { notificationBuilder.perform(manager, intent) }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            false
                        }
                        if (!success && manager.sessionId == actionOwner.value) {
                            Toast.makeText(
                                applicationContext,
                                com.oppzippy.openscq30.ui.tr("Aktion nicht bestätigt", "Action unconfirmed"),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        sendNotification()
                    }
                }

                ACTION_SEND_NOTIFICATION -> {
                    sendNotification()
                }

                ACTION_SET_SETTING_VALUE -> {
                    lifecycleScope.launch {
                        val settingId = intent.getStringExtra(INTENT_EXTRA_SETTING_ID)
                        val value =
                            IntentCompat.getParcelableExtra(intent, INTENT_EXTRA_SETTING_VALUE, Value::class.java)
                        if (settingId != null && value != null) {
                            connectionStatusFlow.value.let {
                                if (it is ConnectionStatus.Connected) {
                                    touch(it.deviceManager.address)
                                    val device = it.deviceManager.device
                                    try {
                                        it.deviceManager.writing {
                                            device.setSettingValues(listOf(SettingIdValuePair(settingId, value)))
                                        }
                                    } catch (ex: IllegalStateException) {
                                        Log.w(TAG, "device was closed, not setting values", ex)
                                    }
                                }
                            }
                        } else {
                            Log.e(TAG, "$ACTION_SET_SETTING_VALUE requires settingId and value to be set")
                        }
                    }
                }

                ACTION_UPDATE_WIDGET -> {
                    val appWidgetId =
                        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        val manager = GlanceAppWidgetManager(applicationContext)
                        val glanceId = manager.getGlanceIdBy(appWidgetId)
                        lifecycleScope.launch {
                            SettingWidget().updateConnectionStatus(
                                applicationContext,
                                session,
                                connectionStatusFlow.value,
                                glanceId,
                            )
                        }
                    } else {
                        Log.e(TAG, "tried to update widget without specifying EXTRA_APPWIDGET_ID")
                    }
                }
            }
        }
    }

    // System broadcasts are hints only. Verify against Android before closing a session.
    private val radio = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (sessions.value.isEmpty()) return
            val adapter = context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter
            if (adapter?.isEnabled == false) {
                disconnect()
                return
            }
            val device = IntentCompat.getParcelableExtra(
                intent,
                android.bluetooth.BluetoothDevice.EXTRA_DEVICE,
                android.bluetooth.BluetoothDevice::class.java,
            )
            if (android.os.Build.VERSION.SDK_INT >= 33 && intent.getIntExtra(
                    android.bluetooth.BluetoothDevice.EXTRA_TRANSPORT,
                    android.bluetooth.BluetoothDevice.TRANSPORT_AUTO,
                ) == android.bluetooth.BluetoothDevice.TRANSPORT_LE
            ) {
                return
            }
            if (device != null &&
                intent.action == android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED
            ) {
                remove(device.address)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        owner = java.lang.ref.WeakReference(this)
        _isRunning.value = true

        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        clearActions()

        ContextCompat.registerReceiver(
            this,
            broadcastReceiver,
            IntentFilter().apply { ACTIONS.forEach { addAction(it) } },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        ContextCompat.registerReceiver(
            this,
            radio,
            IntentFilter().apply {
                addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        createNotificationChannel()
        createQuickChannels(this)
        // A service may receive many start intents. Observe each stream once per lifetime.
        lifecycleScope.launch {
            connectionStatusFlow.collectLatest {
                if (it == ConnectionStatus.Disconnected) {
                    // A fast failure can precede the binder's first observation.
                    // Release bound clients even if they never saw Connecting.
                    cancelNotification()
                    _isRunning.value = false
                    stopSelf()
                }
            }
        }
        // Observe all control sessions. The dashboard can be showing a different headset.
        lifecycleScope.launch {
            sessions.collectLatest { heldSessions ->
                sendNotification()
                kotlinx.coroutines.coroutineScope {
                    heldSessions.values.forEach { manager ->
                        launch {
                            manager.watchForChangeNotification.collectLatest { sendNotification() }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            val widget by lazy { SettingWidget() }
            suspend fun refresh(status: ConnectionStatus) {
                if (com.oppzippy.openscq30.widget.hasSettingWidgets(applicationContext)) {
                    widget.updateAllConnectionStatus(applicationContext, session, status)
                }
            }
            connectionStatusFlow.collectLatest { connectionStatus ->
                if (connectionStatus !is ConnectionStatus.Connected) {
                    refresh(connectionStatus)
                } else {
                    // StateFlow immediately emits its current value on subscription.
                    connectionStatus.deviceManager.watchForChangeNotification.collectLatest {
                        refresh(connectionStatus)
                    }
                }
            }
        }
    }

    private var stopRouting: (() -> Unit)? = null
    private var output: String? = null

    private fun monitorRouting(enabled: Boolean) {
        if (!enabled) {
            stopRouting?.invoke()
            stopRouting = null
            output = null
        } else if (stopRouting == null) {
            stopRouting = MediaOutputs.observe(this) {
                if (output != it.address) {
                    output = it.address
                    sendNotification()
                }
            }
        }
    }

    private fun actionManager(requested: String?): DeviceConnectionManager? {
        val displayed = actionOwner.value
        val selected = refreshActions(checkRoute = true)
        return selected?.takeIf { acceptsAction(displayed, it.sessionId, requested) }
    }

    private fun actionsEnabled() = preferences.getBoolean(PEERS, false) || preferences.getBoolean(NOISE, false)

    private var request: Job? = null
    private var requestedAddress: String? = null
    private var active: DeviceConnectionManager? = null

    private var persistent = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        _isRunning.value = true
        persistent = (intent?.getBooleanExtra(PERSISTENT, true) ?: true) && canRunConnectedService(this)
        if (persistent) {
            startForeground(NOTIFICATION_ID, notificationBuilder.minimal())
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        intent?.getStringExtra(INTENT_EXTRA_MAC_ADDRESS)?.let { address ->
            if (!address.equals(
                    requestedAddress,
                    ignoreCase = true,
                )
            ) {
                val ticket = if (flags and (START_FLAG_REDELIVERY or START_FLAG_RETRY) == 0) {
                    intent.getLongExtra(TAKE_CONTROL, 0L)
                } else {
                    0L
                }
                connect(address, intent.getBooleanExtra("demo", false), ticket)
            }
        }
        return if (persistent) START_REDELIVER_INTENT else START_NOT_STICKY
    }

    private fun connect(address: String, demo: Boolean, ticket: Long) {
        val explicit = ticket != 0L
        val switching = requestedAddress != null && !demo
        val previous = request
        previous?.cancel()
        failure.value = null
        requestedAddress = address
        active?.takeIf { it.demo }?.let { closeSession(it) }
        val cached = sessions.value[address]
        if (cached != null) {
            foreground(cached)
            return
        }
        connectionStatusFlow.value = ConnectionStatus.Connecting(address)
        active = null
        live.value = null
        request = lifecycleScope.launch {
            val trace = ConnectionTrace()
            trace.mark(Event.REQUEST)
            try {
                previous?.join()
                val device = session.connectWithBackends(
                    connectionBackends(applicationContext, lifecycleScope, trace, switching, explicit && !demo),
                    address,
                )
                try {
                    ensureActive()
                    val manager = DeviceConnectionManager(device, trace, address, demo)
                    held.value = sessions.value + (address to manager)
                    trace.mark(Event.CONNECTED)
                    foreground(manager)
                    manager.monitor = lifecycleScope.launch {
                        manager.connectionStatusFlow.collect { status ->
                            if (status == com.oppzippy.openscq30.lib.bindings.ConnectionStatus.Disconnected &&
                                sessions.value[address] === manager
                            ) {
                                remove(address)
                            }
                        }
                    }
                } catch (failure: Exception) {
                    device.close()
                    throw failure
                }
            } catch (cancelled: CancellationException) {
                trace.mark(Event.CANCELLED)
                if (explicit) rejected.value = ticket
                throw cancelled
            } catch (_: OpenScq30Exception) {
                ensureActive()
                trace.mark(Event.FAILED)
                failure.value = address
                if (explicit) {
                    rejected.value = ticket
                } else {
                    Toast.makeText(applicationContext, R.string.error_connecting, Toast.LENGTH_SHORT).show()
                }
                resumeRemaining()
            }
        }
    }

    // A single dashboard is foregrounded. Other real devices retain their own sockets and monitors.
    private fun foreground(manager: DeviceConnectionManager) {
        requestedAddress = manager.address
        active = manager
        live.value = manager
        takeControls(manager.address)
        manager.lastUse = android.os.SystemClock.elapsedRealtime()
        scheduleRelease()
        connectionStatusFlow.value = ConnectionStatus.Connected(manager)
    }

    private fun resumeRemaining() {
        val next = sessions.value.values.maxByOrNull { it.lastUse }
        if (next != null) {
            requestedAddress = next.address
            active = next
            live.value = next
            connectionStatusFlow.value = ConnectionStatus.Connected(next)
        } else {
            requestedAddress = null
            connectionStatusFlow.value = ConnectionStatus.Disconnected
        }
    }

    private fun closeSession(manager: DeviceConnectionManager) {
        held.value = sessions.value - manager.address
        manager.monitor?.cancel()
        if (manager === active) {
            live.value = null
            active = null
        }
        manager.trace.mark(Event.DISCONNECTED)
        manager.close()
    }

    private fun remove(address: String, reschedule: Boolean = true) {
        val selected = requestedAddress == address
        if (selected) request?.cancel()
        sessions.value[address]?.let(::closeSession)
        if (selected) resumeRemaining()
        if (reschedule) scheduleRelease()
    }

    private fun touch(address: String) {
        val manager = sessions.value[address] ?: return
        manager.lastUse = android.os.SystemClock.elapsedRealtime()
        // A pending check re-reads lastUse. No need to recreate a job on each motion event.
        if (expiry?.isActive != true) scheduleRelease()
    }

    private var expiry: Job? = null

    private fun scheduleRelease() {
        expiry?.cancel()
        val minutes = preferences.getInt(CONTROL_TIMEOUT, 0)
        if (minutes == 0) return
        val now = android.os.SystemClock.elapsedRealtime()
        val delayMs = sessions.value.values.filterNot { it.demo }.mapNotNull {
            remainingIdleMs(minutes, screens.isNotEmpty(), now, it.lastUse)
        }.minOrNull() ?: return
        expiry = lifecycleScope.launch {
            kotlinx.coroutines.delay(delayMs.coerceAtLeast(750L))
            val at = android.os.SystemClock.elapsedRealtime()
            for (manager in sessions.value.values) {
                if (manager.demo || manager.busy ||
                    remainingIdleMs(minutes, screens.isNotEmpty(), at, manager.lastUse) != 0L
                ) {
                    continue
                }
                releaseControls(manager.address)
                remove(manager.address, reschedule = false)
            }
            scheduleRelease()
        }
    }

    private fun disconnect() {
        expiry?.cancel()
        cancelNotification()
        request?.cancel()
        requestedAddress = null
        sessions.value.values.forEach(::closeSession)
        connectionStatusFlow.value = ConnectionStatus.Disconnected
    }

    // Notification glyphs are rasterized and must follow system day/night changes.
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        sendNotification(force = true)
    }

    override fun onDestroy() {
        owner.clear()
        monitorRouting(false)
        super.onDestroy()
        unregisterReceiver(broadcastReceiver)
        unregisterReceiver(radio)
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        cancelNotification()
        disconnect()
        MainScope().launch {
            if (com.oppzippy.openscq30.widget.hasSettingWidgets(applicationContext)) {
                SettingWidget().updateAllConnectionStatus(applicationContext, session, ConnectionStatus.Disconnected)
            }
        }
        _isRunning.value = false
    }

    private fun createNotificationChannel() {
        channel(this)
    }

    private fun clearActions() {
        monitorRouting(false)
        actionOwner.value = null
        notificationBuilder.clear()
    }

    private var queued: Job? = null
    private var forceUpdate = false

    // Coalesce bursts from profile callbacks, settings and the native device.
    private fun sendNotification(force: Boolean = false) {
        forceUpdate = forceUpdate || force
        if (queued?.isActive == true) return
        queued = lifecycleScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            queued = null
            refreshActions()
        }
    }

    private fun prepare(manager: DeviceConnectionManager): NotificationBuilder.Controls? {
        if (manager.connectionStatusFlow.value != com.oppzippy.openscq30.lib.bindings.ConnectionStatus.Connected) {
            return null
        }
        return try {
            val peers = manager.sources(preferences)
            if (!manager.demo && manager.device.model() in sourceModels) {
                val key = "peers-ready-${manager.address}"
                val ready = peers != null
                if (preferences.getBoolean(key, !ready) != ready) preferences.edit().putBoolean(key, ready).apply()
            }
            notificationBuilder.prepare(manager, peers)
        } catch (_: IllegalStateException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun refreshActions(checkRoute: Boolean = false): DeviceConnectionManager? {
        val controls = sessions.value.values.mapNotNull(::prepare)
        val targets = controls.map { it.target }
        monitorRouting(actionsEnabled() && needsRouting(targets))
        val route = if (checkRoute && stopRouting != null) MediaOutputs.currentAddress() else output
        val selected = actionTarget(targets, route, actionOwner.value)
        val next = controls.firstOrNull { it.manager.sessionId == selected?.session }
        if (next != null) {
            try {
                notificationBuilder.refresh(next, forceUpdate)
                forceUpdate = false
                actionOwner.value = next.manager.sessionId
                return next.manager
            } catch (_: SecurityException) {
                // The user may revoke permissions during a handoff.
            } catch (_: IllegalStateException) {
                // The session may have just closed.
            }
        }
        if (actionOwner.value != null || next != null) clearActions()
        return null
    }

    private fun cancelNotification() {
        persistent = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        clearActions()
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    private val binder = MyBinder()

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        return binder
    }

    inner class MyBinder : Binder() {
        fun getService(): DeviceService = this@DeviceService
    }
}

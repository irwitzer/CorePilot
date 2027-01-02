package com.oppzippy.openscq30.ui

import android.util.Log
import android.widget.Toast
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.equalizer.storage.LegacyEqualizerProfile
import com.oppzippy.openscq30.features.equalizer.storage.LegacyEqualizerProfileDao
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.Event
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceConnectionManager
import com.oppzippy.openscq30.features.statusnotification.storage.FeaturedSettingSlot
import com.oppzippy.openscq30.features.statusnotification.storage.FeaturedSettingSlotDao
import com.oppzippy.openscq30.features.statusnotification.storage.QuickPresetSlot
import com.oppzippy.openscq30.features.statusnotification.storage.QuickPresetSlotDao
import com.oppzippy.openscq30.lib.bindings.OpenScq30Exception
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.SettingIdValuePair
import com.oppzippy.openscq30.lib.wrapper.ModifiableSelectCommandInner
import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.lib.wrapper.toValue
import com.oppzippy.openscq30.ui.utils.ToastHandler
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

class DeviceSettingsManager(
    session: OpenScq30Session,
    parent: Job,
    private val deviceManager: DeviceConnectionManager,
    private val quickPresetSlotDao: QuickPresetSlotDao,
    private val featuredSettingSlotDao: FeaturedSettingSlotDao,
    legacyEqualizerProfileDao: LegacyEqualizerProfileDao,
    private val toastHandler: ToastHandler,
) : AutoCloseable {
    private val coroutineScope = CoroutineScope(Job(parent))
    private val quickPresetHandler = session.quickPresetHandler()
    private val device = deviceManager.device

    private val _quickPresetsFlow = MutableStateFlow(emptyList<QuickPreset>())
    val quickPresetsFlow = _quickPresetsFlow.asStateFlow()

    companion object {
        const val TAG = "DeviceSettingsManager"
    }

    init {
        coroutineScope.launch { refreshQuickPresets() }
    }

    override fun close() {
        coroutineScope.cancel()
        quickPresetHandler.close()
    }

    fun setSettingValues(settingValues: List<Pair<String, Value>>) {
        deviceManager.trace.mark(Event.SETTINGS_REQUESTED)
        coroutineScope.launch {
            try {
                deviceManager.writing {
                    device.setSettingValues(
                        settingValues.map { (settingId, value) ->
                            SettingIdValuePair(settingId, value)
                        },
                    )
                    deviceManager.trace.mark(Event.SETTINGS_SENT)
                }
            } catch (ex: OpenScq30Exception) {
                deviceManager.trace.mark(Event.SETTINGS_FAILED)
                Log.e(TAG, "error setting values of settings")
                toastHandler.add(R.string.error_changing_settings, Toast.LENGTH_SHORT)
            } catch (ex: IllegalStateException) {
                Log.w(TAG, "device was closed, not setting values", ex)
            }
        }
    }

    // Add copies the active curve. Verify that the copy is present before removing the old name.
    internal fun renameCurve(current: String, replacement: String) {
        val id = "customEqualizerProfile"
        fun profiles() = device.readSettings("equalizer").firstOrNull {
            it.id == id
        }?.value as? Setting.ModifiableSelectSetting
        coroutineScope.launch {
            try {
                deviceManager.writing {
                    val before = profiles()
                    if (before?.value != current || current !in before.setting.options ||
                        replacement.isBlank() || replacement in before.setting.options
                    ) {
                        return@writing
                    }
                    device.setSettingValues(
                        listOf(SettingIdValuePair(id, ModifiableSelectCommandInner.Add(replacement).toValue())),
                    )
                    val saved = profiles()
                    if (saved != null && replacement in saved.setting.options &&
                        saved.value in listOf(current, replacement)
                    ) {
                        device.setSettingValues(
                            listOf(SettingIdValuePair(id, ModifiableSelectCommandInner.Remove(current).toValue())),
                        )
                    } else {
                        toastHandler.add(R.string.error_changing_settings, Toast.LENGTH_SHORT)
                    }
                }
            } catch (_: OpenScq30Exception) {
                toastHandler.add(R.string.error_changing_settings, Toast.LENGTH_SHORT)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: IllegalStateException) {
                Log.w(TAG, "Device closed while renaming curve")
            }
        }
    }

    internal suspend fun boomState(pause: Boolean = false): Boolean? {
        check(model.isPilotSpeaker())
        try {
            val command = if (pause) {
                SettingIdValuePair("boomPlayback", false.toValue())
            } else {
                SettingIdValuePair("boomRefresh", true.toValue())
            }
            deviceManager.writing { device.setSettingValues(listOf(command)) }
            return (
                device.readSettings("miscellaneous").firstOrNull { it.id == "boomPlayback" }?.value
                    as? Setting.ToggleSetting
                )?.value
        } catch (_: OpenScq30Exception) {
            return null
        } catch (_: IllegalStateException) {
            return null
        }
    }

    internal val address = deviceManager.address
    internal val model = device.model()

    // Keep a switch alive across recompositions, but never across device sessions.
    internal data class Switch(
        val target: String,
        val keep: String,
        val previous: String?,
        val result: Boolean? = null,
        val restoring: Boolean = false,
        val restored: Boolean = false,
        val recoveryFailed: Boolean = false,
    )
    private val currentSwitch = MutableStateFlow<Switch?>(null)
    internal val switching = currentSwitch.asStateFlow()
    private val failed = MutableStateFlow<Switch?>(null)
    internal val lastFailure = failed.asStateFlow()
    internal fun dismissFailure() {
        failed.value = null
    }

    private var switchJob: kotlinx.coroutines.Job? = null

    internal fun switchTo(target: String, keep: String, previous: String?, recover: Boolean) {
        val fallback = (currentSwitch.value ?: failed.value)?.takeIf { it.keep == keep }?.previous
        val older = switchJob
        older?.cancel()
        failed.value = null
        val request = Switch(target, keep, previous ?: fallback)
        currentSwitch.value = request
        val changes = getSettingsInCategoryFlow("dualConnections").map { items ->
            val list = items.toMap()
            val peers = list["dualConnectionsDevices"] as? Setting.MultiSelectWithRemoveSetting
            if ((list["dualConnections"] as? Setting.ToggleSetting)?.value == true && peers != null) {
                PeerState(peers.setting.options, peers.values)
            } else {
                PeerState(emptyList(), emptyList())
            }
        }
        switchJob = coroutineScope.launch(Dispatchers.Main.immediate) {
            older?.join()
            val trace = com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace()
            trace.mark(Event.REQUEST)
            try {
                val result = if (!deviceManager.switchLock.tryLock()) {
                    SwitchResult.FAILED
                } else {
                    try {
                        switchPeers(changes, keep, target, previous, recover, { event ->
                            trace.mark(event)
                            if (event == Event.RESTORING) currentSwitch.value = request.copy(restoring = true)
                        }, retryFallback = fallback) { desired ->
                            trace.mark(Event.SETTINGS_REQUESTED)
                            device.setSettingValues(
                                listOf(SettingIdValuePair("dualConnectionsDevices", desired.toValue())),
                            )
                            trace.mark(Event.SETTINGS_SENT)
                        }
                    } finally {
                        deviceManager.switchLock.unlock()
                    }
                }
                val success = result == SwitchResult.CONNECTED
                val completed = request.copy(
                    result = success,
                    restored = result == SwitchResult.RESTORED,
                    recoveryFailed =
                        result == SwitchResult.RECOVERY_FAILED,
                )
                trace.mark(
                    when (result) {
                        SwitchResult.CONNECTED -> Event.SWITCH_CONFIRMED
                        SwitchResult.RESTORED -> Event.RESTORED
                        SwitchResult.RECOVERY_FAILED -> Event.RECOVERY_FAILED
                        else -> Event.SETTINGS_FAILED
                    },
                )
                failed.value = completed.takeUnless { success }
                currentSwitch.value = completed
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                trace.mark(Event.CANCELLED)
                throw cancelled
            }
        }
    }

    internal fun clearSwitch(request: Switch) {
        if (request.result != null) currentSwitch.compareAndSet(request, null)
    }

    val categoryIdsFlow: Flow<List<String>> = DeviceSnapshot(deviceManager.watchForChangeNotification) {
        try {
            device.categories()
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }

    // Cached flows are scoped to this connection. The UI only subscribes to
    // visible categories, and one notification requires one native read.
    private val categories = mutableMapOf<String, Flow<List<Pair<String, Setting>>>>()

    fun getSettingsInCategoryFlow(categoryId: String): Flow<List<Pair<String, Setting>>> =
        categories.getOrPut(categoryId) { observeSettings(categoryId) }

    val allSettingsFlow: Flow<List<Pair<String, Setting>>> = observeSettings(null)

    private fun observeSettings(categoryId: String?) = DeviceSnapshot(deviceManager.watchForChangeNotification) {
        try {
            val result = device.readSettings(categoryId).map { entry -> entry.id to entry.value }
            if (categoryId == "dualConnections") deviceManager.trace.mark(Event.PEERS_UPDATED)
            result
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }

    private val notificationOwner = slotOwner(model, address)

    val featuredSettingSlots = featuredSettingSlotDao.allSettingIds(notificationOwner).map { slots ->
        // Show a fixed number of slots
        List(2) { slots.getOrNull(it) }
    }

    fun setFeaturedSettingSlot(index: Int, settingId: String?) {
        coroutineScope.launch {
            if (settingId != null) {
                featuredSettingSlotDao.upsert(FeaturedSettingSlot(notificationOwner, index, settingId))
            } else {
                featuredSettingSlotDao.delete(notificationOwner, index)
            }
        }
    }

    val quickPresetSlots = quickPresetSlotDao.allNames(notificationOwner).map { slots ->
        // Show a fixed number of slots
        List(2) { slots.getOrNull(it) }
    }

    fun setQuickPresetSlot(index: Int, name: String?) {
        coroutineScope.launch {
            if (name != null) {
                quickPresetSlotDao.upsert(QuickPresetSlot(notificationOwner, index, name))
            } else {
                quickPresetSlotDao.delete(notificationOwner, index)
            }
        }
    }

    private val editLock = kotlinx.coroutines.sync.Mutex()

    private fun liveSettings() = device.readSettings(null).associate { it.id to it.value }

    fun activateQuickPreset(name: String) {
        coroutineScope.launch {
            editLock.withLock {
                try {
                    val preset = quickPresetsFlow.value.firstOrNull { it.name == name } ?: return@withLock
                    if (!canActivate(preset, liveSettings())) {
                        toastHandler.add(R.string.error_activating_quick_preset, Toast.LENGTH_SHORT)
                        return@withLock
                    }
                    deviceManager.writing { quickPresetHandler.activate(device, name) }
                } catch (_: OpenScq30Exception) {
                    toastHandler.add(R.string.error_activating_quick_preset, Toast.LENGTH_SHORT)
                } catch (_: IllegalStateException) {
                    // The user switched devices.
                }
            }
        }
    }

    suspend fun saveQuickPreset(preset: QuickPreset): Boolean = editLock.withLock {
        try {
            if (!canActivate(preset, liveSettings())) return@withLock false
            if (!quickPresetHandler.saveSelection(device, preset)) return@withLock false
            refreshQuickPresets()
            true
        } catch (_: OpenScq30Exception) {
            false
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun deleteQuickPreset(name: String) {
        coroutineScope.launch {
            editLock.withLock {
                try {
                    quickPresetHandler.delete(device, name)
                    refreshQuickPresets()
                } catch (ex: OpenScq30Exception) {
                    Log.e(TAG, "error deleting quick preset", ex)
                    toastHandler.add(R.string.error_deleting_quick_preset, Toast.LENGTH_SHORT)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: IllegalStateException) {
                    // This device session closed while waiting for an earlier edit.
                }
            }
        }
    }

    private suspend fun refreshQuickPresets() {
        _quickPresetsFlow.value = quickPresetHandler.quickPresets(device).sortedBy { it.name }
    }

    val legacyEqualizerProfilesFlow = legacyEqualizerProfileDao.all()

    fun migrateLegacyEqualizerProfile(legacyEqualizerProfile: LegacyEqualizerProfile) {
        val oldVolumeAdjustments = device.setting("volumeAdjustments") ?: return
        if (oldVolumeAdjustments !is Setting.EqualizerSetting) return

        coroutineScope.launch {
            try {
                deviceManager.writing {
                    device.setSettingValues(
                        listOf(
                            SettingIdValuePair(
                                "volumeAdjustments",
                                legacyEqualizerProfile.getVolumeAdjustments().map { (it * 10.0).roundToInt().toShort() }
                                    .toValue(),
                            ),
                            SettingIdValuePair(
                                "customEqualizerProfile",
                                Value.ModifiableSelectCommand(
                                    ModifiableSelectCommandInner.Add(legacyEqualizerProfile.name),
                                ),
                            ),
                            SettingIdValuePair("volumeAdjustments", oldVolumeAdjustments.toValue()),
                        ),
                    )
                }
            } catch (ex: OpenScq30Exception) {
                Log.e(TAG, "error migrating legacy equalizer profile", ex)
                toastHandler.add(R.string.error_migrating_legacy_profile, Toast.LENGTH_SHORT)
            }
        }
    }
}

// Names and list positions are deliberately excluded from routing decisions.
internal fun canSwitch(
    options: List<String>,
    active: List<String>,
    keep: String,
    target: String,
    previous: String?,
): Boolean = target != keep && target in options && keep in options && target !in active &&
    active.toSet() == listOfNotNull(keep, previous).toSet()

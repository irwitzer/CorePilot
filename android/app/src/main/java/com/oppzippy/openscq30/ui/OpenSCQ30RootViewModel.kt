package com.oppzippy.openscq30.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oppzippy.openscq30.android.IntentFactory
import com.oppzippy.openscq30.features.equalizer.storage.LegacyEqualizerProfileDao
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.features.statusnotification.storage.FeaturedSettingSlotDao
import com.oppzippy.openscq30.features.statusnotification.storage.QuickPresetSlotDao
import com.oppzippy.openscq30.features.whatsnew.Version2BreakingChangesMessage
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.ui.utils.ToastHandler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

@HiltViewModel
class OpenSCQ30RootViewModel @Inject constructor(
    private val session: dagger.Lazy<OpenScq30Session>,
    private val application: Application,
    private val intentFactory: IntentFactory,
    private val quickPresetSlotDao: QuickPresetSlotDao,
    private val featuredSettingSlotDao: FeaturedSettingSlotDao,
    private val legacyEqualizerProfileDao: LegacyEqualizerProfileDao,
    val version2BreakingChangesMessage: Version2BreakingChangesMessage,
    val toastHandler: ToastHandler = ToastHandler(),
) : AndroidViewModel(application) {
    private val deviceServiceConnection = DeviceServiceConnection()
    private var bound = false
    internal val takeoverTicket = androidx.compose.runtime.mutableLongStateOf(0L)
    val connectionStatusFlow = deviceServiceConnection.connectionStatusFlow.asStateFlow()

    var deviceSettingsManager = MutableStateFlow<DeviceSettingsManager?>(null)
        private set

    companion object {
        const val TAG = "OpenSCQ30RootViewModel"
    }

    init {
        viewModelScope.launch {
            DeviceService.isRunning.collectLatest { isRunning ->
                if (isRunning) bindDeviceService() else unbindDeviceService()
            }
        }

        viewModelScope.launch {
            var wasActive = false
            connectionStatusFlow.collect {
                if (wasActive && it == ConnectionStatus.Disconnected) unbindDeviceService()
                wasActive = it != ConnectionStatus.Disconnected
                deviceSettingsManager.value?.close()
                if (it is ConnectionStatus.Connected) {
                    deviceSettingsManager.value = DeviceSettingsManager(
                        session = session.get(),
                        deviceManager = it.deviceManager,
                        parent = coroutineContext.job,
                        quickPresetSlotDao = quickPresetSlotDao,
                        featuredSettingSlotDao = featuredSettingSlotDao,
                        legacyEqualizerProfileDao = legacyEqualizerProfileDao,
                        toastHandler = toastHandler,
                    )
                } else {
                    deviceSettingsManager.value = null
                }
            }
        }
    }

    fun selectDevice(macAddress: String, persistent: Boolean = false, demo: Boolean = false, takeover: Long = 0L) {
        val intent = intentFactory(application, DeviceService::class.java)
        intent.putExtra(DeviceService.INTENT_EXTRA_MAC_ADDRESS, macAddress)
        intent.putExtra(DeviceService.PERSISTENT, persistent)
        intent.putExtra("demo", demo)
        if (takeover != 0L && !demo) intent.putExtra(DeviceService.TAKE_CONTROL, takeover)
        if (persistent) application.startForegroundService(intent) else application.startService(intent)
        bindDeviceService()
    }

    private fun bindDeviceService() {
        if (bound) return
        try {
            bound = application.bindService(
                intentFactory(application, DeviceService::class.java),
                deviceServiceConnection,
                0,
            )
        } catch (ex: SecurityException) {
            Log.e(TAG, "failed to bind service", ex)
            stopDeviceService()
        }
    }

    private fun unbindDeviceService() {
        if (!bound) return
        bound = false
        application.unbindService(deviceServiceConnection)
        deviceServiceConnection.onServiceDisconnected(null)
    }

    override fun onCleared() {
        deviceSettingsManager.value?.close()
        if (DeviceService.keepWhenUnbound()) unbindDeviceService() else stopDeviceService()
    }

    fun stopDeviceService() {
        unbindDeviceService()
        application.stopService(intentFactory(application, DeviceService::class.java))
    }
}

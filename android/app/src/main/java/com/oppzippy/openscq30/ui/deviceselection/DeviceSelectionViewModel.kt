package com.oppzippy.openscq30.ui.deviceselection

import android.app.Activity
import android.app.Application
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.IntentSender
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oppzippy.openscq30.MainActivity
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.connectionBackends
import com.oppzippy.openscq30.lib.bindings.OpenScq30Exception
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.wrapper.ConnectionDescriptor
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.room.AppDatabase
import com.oppzippy.openscq30.ui.removeSlots
import com.oppzippy.openscq30.ui.scopeSlots
import com.oppzippy.openscq30.ui.utils.ToastHandler
import com.oppzippy.openscq30.widget.SettingWidget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@HiltViewModel
class DeviceSelectionViewModel @Inject constructor(
    private val application: Application,
    private val sessionProvider: dagger.Lazy<OpenScq30Session>,
    private val database: dagger.Lazy<AppDatabase>,
    private val toastHandler: ToastHandler,
) : AndroidViewModel(application) {
    companion object {
        const val TAG = "DeviceSelectionViewModel"
    }

    private val _pairedDevices = MutableStateFlow<List<PairedDevice>?>(null)
    val pairedDevices = _pairedDevices.asStateFlow()

    private val refreshLock = Mutex()

    // Opening the native SQLite session can run migrations. Do not block the
    // first composition or create a session while waiting for permission.
    private suspend fun session() = withContext(Dispatchers.IO) { sessionProvider.get() }

    init {
        viewModelScope.launch {
            val widget = SettingWidget()
            pairedDevices.filterNotNull().collectLatest { devices ->
                widget.updatePairedDevices(application, devices)
            }
        }
    }

    fun pair(activity: Activity, pairedDevice: PairedDevice, onPaired: () -> Unit) {
        if (pairedDevice.isDemo) {
            savePairing(pairedDevice, onPaired)
        } else {
            pairReal(activity, pairedDevice, onPaired)
        }
    }

    private fun savePairing(pairedDevice: PairedDevice, onPaired: () -> Unit) {
        viewModelScope.launch {
            try {
                session().pair(pairedDevice)
                reload()
                onPaired()
            } catch (ex: OpenScq30Exception) {
                Log.e(TAG, "Failed to save pairing", ex)
                toastHandler.add(R.string.error_pairing, Toast.LENGTH_SHORT)
            }
        }
    }

    private fun pairReal(activity: Activity, pairedDevice: PairedDevice, onPaired: () -> Unit) {
        val pairingRequest = AssociationRequest.Builder()
            .apply {
                this.setSingleDevice(true)
                this.addDeviceFilter(
                    BluetoothDeviceFilter.Builder().apply {
                        this.setAddress(pairedDevice.macAddress)
                    }.build(),
                )
            }
            .build()
        val deviceManager = activity.getSystemService(CompanionDeviceManager::class.java)
        deviceManager.associate(
            pairingRequest,
            object : CompanionDeviceManager.Callback() {
                @Deprecated(
                    "Deprecated in Java",
                    ReplaceWith(
                        "super.onDeviceFound(intentSender)",
                        "android.companion.CompanionDeviceManager.Callback",
                    ),
                )
                override fun onAssociationCreated(associationInfo: AssociationInfo) {
                    savePairing(pairedDevice, onPaired)
                }

                @Deprecated("Deprecated in Java")
                override fun onDeviceFound(intentSender: IntentSender) {
                    MainActivity.onPaired = {
                        savePairing(pairedDevice, onPaired)
                    }
                    activity.startIntentSenderForResult(
                        intentSender,
                        0,
                        null,
                        0,
                        0,
                        0,
                    )
                }

                override fun onFailure(error: CharSequence?) {
                    Log.w(TAG, "error pairing: $error")
                    toastHandler.add(R.string.error_pairing, Toast.LENGTH_SHORT)
                }
            },
            null,
        )
    }

    fun unpair(activity: Activity, pairedDevice: PairedDevice) {
        viewModelScope.launch {
            // Unpair before removing the association, since if something goes wrong, it's less broken to still be
            // associated but not be paired with openscq30_lib rather than the other way around. The other way around would
            // show the user a device available to connect to that we can't actually connect to.
            session().unpair(pairedDevice.macAddress)
            withContext(Dispatchers.IO) { database.get().removeSlots(pairedDevice) }
            forgetDevice(application, pairedDevice.macAddress)
            reload()
            if (!pairedDevice.isDemo) {
                val deviceManager = activity.getSystemService(CompanionDeviceManager::class.java)
                // CompanionDeviceManager.disassociate is case sensitive
                deviceManager
                    .associations
                    .find { it.equals(pairedDevice.macAddress, ignoreCase = true) }
                    ?.let {
                        Log.i(TAG, "removing companion association")
                        deviceManager.disassociate(it)
                    }
            }
        }
    }

    fun refreshPairedDevices() {
        viewModelScope.launch { reload() }
    }

    // Serialize reads so a slow initial query cannot overwrite a completed pairing.
    private suspend fun reload() = refreshLock.withLock {
        val devices = session().pairedDevices()
        if (_pairedDevices.value == null && devices.any { !it.isDemo }) {
            withContext(Dispatchers.IO) { database.get().scopeSlots(devices) }
        }
        _pairedDevices.value = devices
    }

    suspend fun listDevices(model: String, isDemoMode: Boolean): List<ConnectionDescriptor> = if (isDemoMode) {
        session().listDemoDevices(model)
    } else {
        session().listDevicesWithBackends(connectionBackends(application, viewModelScope), model)
    }
}

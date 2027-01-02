@file:Suppress("DEPRECATION")
@file:android.annotation.SuppressLint("MissingPermission")

package com.oppzippy.openscq30.ui.deviceselection

import android.app.Activity
import android.bluetooth.BluetoothStatusCodes
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

internal enum class RenameStep { SETTINGS, ASSOCIATE, WRITE }

internal fun renameStep(sdk: Int, available: Boolean, associated: Boolean) = when {
    sdk < 31 || !available -> RenameStep.SETTINGS
    associated -> RenameStep.WRITE
    else -> RenameStep.ASSOCIATE
}

internal fun CompanionDeviceManager.hasDevice(address: String) = if (Build.VERSION.SDK_INT >= 33) {
    myAssociations.any { address.equals(it.deviceMacAddress?.toString(), ignoreCase = true) }
} else {
    associations.any { address.equals(it, ignoreCase = true) }
}

internal fun singleDeviceRequest(address: String): AssociationRequest = AssociationRequest.Builder()
    .setSingleDevice(true)
    .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(address).build())
    .build()

private fun Context.associationStep(address: String): RenameStep = runCatching {
    val manager = getSystemService(CompanionDeviceManager::class.java)
    renameStep(
        Build.VERSION.SDK_INT,
        manager != null && remote(this, address) != null,
        manager?.hasDevice(address) == true,
    )
}.getOrDefault(RenameStep.SETTINGS)

// Keep this association independent of driver registration. The system result belongs
// to this dialog only. Cancel never clears a saved OwlSwitch name.
@Composable
internal fun AndroidAliasButton(
    address: String,
    name: String,
    pending: Boolean,
    onPending: (Boolean) -> Unit,
    success: () -> Unit,
) {
    val context = LocalContext.current
    var useSettings by rememberSaveable(address) { mutableStateOf(Build.VERSION.SDK_INT < 31) }
    var requested by rememberSaveable(address) { mutableStateOf<String?>(null) }
    var check by rememberSaveable(address) { mutableStateOf(false) }
    var waitingForSystem by rememberSaveable(address) { mutableStateOf(false) }
    var error by rememberSaveable(address) { mutableStateOf(false) }
    fun stop(fallback: Boolean) {
        requested = null
        waitingForSystem = false
        check = false
        useSettings = fallback
        onPending(false)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        waitingForSystem = false
        if (it.resultCode == Activity.RESULT_OK) check = true else stop(false)
    }

    LaunchedEffect(requested, check, waitingForSystem) {
        val value = requested ?: return@LaunchedEffect
        if (waitingForSystem) return@LaunchedEffect
        val step = context.associationStep(address)
        if (step == RenameStep.ASSOCIATE && !check) {
            val manager = context.getSystemService(CompanionDeviceManager::class.java)
            val callback = object : CompanionDeviceManager.Callback() {
                @Deprecated("Compatibility callback for Android 12 and newer")
                override fun onDeviceFound(intentSender: IntentSender) {
                    if (!isActive || waitingForSystem) return
                    waitingForSystem = true
                    runCatching { launcher.launch(IntentSenderRequest.Builder(intentSender).build()) }
                        .onFailure { stop(true) }
                }
                override fun onFailure(error: CharSequence?) {
                    if (isActive && !waitingForSystem) stop(true)
                }
            }
            runCatching { requireNotNull(manager).associate(singleDeviceRequest(address), callback, null) }
                .onFailure { stop(true) }
            delay(30_000)
            if (!waitingForSystem && requested == value) stop(true)
            return@LaunchedEffect
        }
        if (Build.VERSION.SDK_INT < 31 || step != RenameStep.WRITE) {
            stop(true)
            return@LaunchedEffect
        }
        val device = remote(context, address)
        val accepted = runCatching { device?.setAlias(value) == BluetoothStatusCodes.SUCCESS }.getOrDefault(false)
        if (accepted) {
            repeat(8) {
                if (systemAlias(context, address) == value) {
                    stop(false)
                    success()
                    return@LaunchedEffect
                }
                delay(125)
            }
        }
        stop(true)
    }
    TextButton(enabled = !pending && (useSettings || name.isNotBlank()), onClick = {
        error = false
        if (useSettings) {
            error = runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }.isFailure
        } else {
            requested = name.trim()
            onPending(true)
        }
    }) {
        Text(
            when {
                pending -> tr("Android wird angefragt …", "Waiting for Android …")
                useSettings -> tr("In Bluetooth-Einstellungen ändern", "Rename in Bluetooth settings")
                else -> tr("Android-Namen ändern", "Rename in Android")
            },
        )
    }
    if (error) Text(tr("Einstellungen nicht verfügbar", "Settings unavailable"))
}

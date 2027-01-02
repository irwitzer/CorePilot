package com.oppzippy.openscq30.ui

import android.app.Activity
import android.companion.AssociationInfo
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.oppzippy.openscq30.ui.deviceselection.hasDevice
import com.oppzippy.openscq30.ui.deviceselection.singleDeviceRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

internal fun Context.hasDirectAccess(address: String) = Build.VERSION.SDK_INT >= 37 &&
    runCatching { getSystemService(CompanionDeviceManager::class.java)?.hasDevice(address) == true }.getOrDefault(false)

internal enum class AccessResult { GRANTED, CANCELLED, UNAVAILABLE }

// A successful picker result alone is insufficient. Verify the exact address even if
// Android creates an association without a picker or publishes it slightly later.
internal suspend fun verifyAccess(result: AccessResult, associated: () -> Boolean): AccessResult {
    if (result != AccessResult.GRANTED) return result
    repeat(10) {
        if (associated()) return AccessResult.GRANTED
        delay(100)
    }
    return AccessResult.UNAVAILABLE
}

@RequiresApi(37)
@Composable
internal fun DirectAccess(address: String, onResult: (AccessResult) -> Unit) {
    val context = LocalContext.current
    val finish by rememberUpdatedState(onResult)
    val result = remember(address) { CompletableDeferred<AccessResult>() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        result.complete(if (it.resultCode == Activity.RESULT_OK) AccessResult.GRANTED else AccessResult.CANCELLED)
    }
    LaunchedEffect(address) {
        if (context.hasDirectAccess(address)) {
            finish(AccessResult.GRANTED)
            return@LaunchedEffect
        }
        var showing = false
        val callback = object : CompanionDeviceManager.Callback() {
            override fun onAssociationPending(intentSender: IntentSender) {
                if (!isActive || showing || result.isCompleted) return
                showing = true
                runCatching { picker.launch(IntentSenderRequest.Builder(intentSender).build()) }
                    .onFailure { result.complete(AccessResult.UNAVAILABLE) }
            }
            override fun onAssociationCreated(associationInfo: AssociationInfo) {
                if (!showing) result.complete(AccessResult.GRANTED)
            }
            override fun onFailure(error: CharSequence?) {
                if (!showing) result.complete(AccessResult.UNAVAILABLE)
            }
        }
        runCatching {
            val manager = checkNotNull(context.getSystemService(CompanionDeviceManager::class.java))
            manager.associate(singleDeviceRequest(address), context.mainExecutor, callback)
        }.onFailure { result.complete(AccessResult.UNAVAILABLE) }
        val answer = withTimeoutOrNull(30_000) { result.await() }
            ?: if (showing) result.await() else AccessResult.UNAVAILABLE
        finish(verifyAccess(answer) { context.hasDirectAccess(address) })
    }
}

// Ask before waking the speaker so the picker does not cost us its reconnect window.
@Composable
internal fun rememberPowerRequest(address: String, change: (Boolean, Boolean) -> Unit): (Boolean) -> Unit {
    val context = LocalContext.current
    var asking by remember(address) { mutableStateOf(false) }
    var fallback by remember(address) { mutableStateOf(false) }
    if (asking && Build.VERSION.SDK_INT >= 37) {
        DirectAccess(address) {
            asking = false
            if (it == AccessResult.GRANTED) change(true, true) else fallback = true
        }
    }
    if (fallback) {
        AlertDialog(
            onDismissRequest = { fallback = false },
            title = { Text(tr("Nur einschalten?", "Power on only?")) },
            text = {
                Text(
                    tr(
                        "Ohne Android-Freigabe kann OwlSwitch die Audioverbindung nicht selbst anfordern.",
                        "Without Android approval OwlSwitch cannot request the audio connection.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    fallback = false
                    change(true, false)
                }) { Text(tr("Nur einschalten", "Power on only")) }
            },
            dismissButton = { TextButton(onClick = { fallback = false }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
    return { target ->
        if (!asking && !fallback) {
            if (target && Build.VERSION.SDK_INT >= 37 && !context.hasDirectAccess(address)) {
                asking = true
            } else {
                change(target, target)
            }
        }
    }
}

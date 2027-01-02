package com.oppzippy.openscq30.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// A profile change can recompose or remove the list while the GATT command is in flight.
internal class RemotePower : ViewModel() {
    var awake by mutableStateOf<Boolean?>(null)
        private set
    var switching by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    private var reading: Job? = null
    private var commandId = 0

    suspend fun refresh(read: suspend () -> Boolean?) {
        if (switching) return
        coroutineScope {
            reading?.cancelAndJoin()
            if (!switching) reading = launch { awake = read() }
        }
    }

    fun toggle(target: Boolean = awake != true, command: suspend (Boolean) -> Boolean?) {
        if (switching) return
        val attempt = ++commandId
        switching = true
        awake = null
        failed = false
        viewModelScope.launch {
            try {
                reading?.cancelAndJoin()
                awake = command(target)
                failed = awake != target
            } finally {
                switching = false
            }
            if (failed) {
                delay(1800)
                if (attempt == commandId && !switching) failed = false
            }
        }
    }
}

@Composable
internal fun PowerLink(address: String, linked: Boolean) {
    val context = LocalContext.current.applicationContext
    val actions = LocalBluetooth.current
    val power: RemotePower = viewModel(key = "remote-power-$address")
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(address, linked, owner) {
        owner.lifecycle.currentStateFlow.collect {
            if (it == androidx.lifecycle.Lifecycle.State.RESUMED) {
                power.refresh { BoomTwo(context, address).power()?.awake }
            }
        }
    }
    val action = when {
        power.switching -> tr("Schaltvorgang läuft", "Changing power")
        power.failed -> tr("Schalten nicht bestätigt", "Power change unconfirmed")
        power.awake == true -> tr("Ausschalten", "Power off")
        else -> tr("Einschalten", "Power on")
    }
    val switch = rememberPowerRequest(address) { target, connect ->
        if (!target) actions.cancelMedia(address)
        power.toggle(target) {
            BoomTwo(context, address).changePower(it) {
                if (connect) actions.requestMedia(address)
            }?.awake
        }
    }
    PowerButton(power.awake == true, power.switching, power.failed, action) {
        switch(power.awake != true)
    }
}

@Composable
internal fun PowerButton(on: Boolean, busy: Boolean, error: Boolean, label: String, press: () -> Unit) {
    IconButton(
        onClick = press,
        enabled = !busy,
        modifier = Modifier.testTag("remote-power").semantics { contentDescription = label },
    ) {
        val surface = if (!on && !error && paper.luminance() > .5f) {
            Modifier.background(Color(0xFF46596A), androidx.compose.foundation.shape.CircleShape)
        } else {
            Modifier
        }
        Box(Modifier.size(35.dp).then(surface), contentAlignment = Alignment.Center) {
            val color = when {
                error -> MaterialTheme.colorScheme.error
                on -> mint
                else -> Color.White
            }
            Glyph("power", color, 23)
            if (busy) {
                CircularProgressIndicator(
                    Modifier.size(35.dp).testTag("power-progress"),
                    color = mint,
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

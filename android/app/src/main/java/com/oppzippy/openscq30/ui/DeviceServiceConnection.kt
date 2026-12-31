package com.oppzippy.openscq30.ui

import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DeviceServiceConnection : ServiceConnection {
    val connectionStatusFlow = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    private var serviceConnectionScope: CoroutineScope? = null

    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
        val myServiceBinder = binder as DeviceService.MyBinder
        val service = myServiceBinder.getService()

        serviceConnectionScope?.cancel()
        serviceConnectionScope = CoroutineScope(Job() + Dispatchers.Main)

        serviceConnectionScope?.launch {
            service.connectionStatusFlow.collectLatest { connectionStatus ->
                this@DeviceServiceConnection.connectionStatusFlow.value = connectionStatus
            }
        }
    }

    override fun onBindingDied(name: ComponentName?) {
        onServiceDisconnected(name)
    }

    override fun onNullBinding(name: ComponentName?) {
        onServiceDisconnected(name)
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        serviceConnectionScope?.cancel()
        serviceConnectionScope = null
        connectionStatusFlow.value = ConnectionStatus.Disconnected
    }
}

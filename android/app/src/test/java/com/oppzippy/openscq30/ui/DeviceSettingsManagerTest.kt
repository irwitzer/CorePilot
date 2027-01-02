package com.oppzippy.openscq30.ui

import android.content.Intent
import com.oppzippy.openscq30.OpenSCQ30Application
import com.oppzippy.openscq30.android.IntentFactory
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.junit4.MockKRule
import io.mockk.mockk
import io.mockk.verify
import org.junit.Rule
import org.junit.Test

class DeviceSettingsManagerTest {
    @get:Rule
    val mockkRule = MockKRule(this)

    @RelaxedMockK
    lateinit var application: OpenSCQ30Application

    @MockK
    lateinit var intentFactory: IntentFactory

    @Test
    fun connectedServiceRequiresBluetoothAccessOnModernAndroid() {
        val permission = android.Manifest.permission.BLUETOOTH_CONNECT
        every { application.checkSelfPermission(permission) } returns
            android.content.pm.PackageManager.PERMISSION_DENIED
        check(!DeviceService.canRunConnectedService(application, 37))
        check(!DeviceService.canRunConnectedService(application, 31))
        check(DeviceService.canRunConnectedService(application, 30))
        every { application.checkSelfPermission(permission) } returns
            android.content.pm.PackageManager.PERMISSION_GRANTED
        check(DeviceService.canRunConnectedService(application, 37))
    }

    @Test
    fun startsServiceWhenSelectingDevice() {
        val mockIntent: Intent = mockk(relaxed = true)
        every { intentFactory(any(), any()) } returns mockIntent

        val viewModel = OpenSCQ30RootViewModel(
            session = dagger.Lazy { error("Selecting a device must not open the database on the UI thread") },
            quickPresetSlotDao = mockk(relaxed = true),
            legacyEqualizerProfileDao = mockk(relaxed = true),
            featuredSettingSlotDao = mockk(relaxed = true),
            intentFactory = intentFactory,
            application = application,
            version2BreakingChangesMessage = mockk(),
        )

        every { application.bindService(mockIntent, any(), any() as Int) } returns true
        viewModel.selectDevice("00:00:00:00:00:00")
        verify { mockIntent.putExtra(DeviceService.INTENT_EXTRA_MAC_ADDRESS, "00:00:00:00:00:00") }
        verify(exactly = 1) { application.startService(mockIntent) }
        viewModel.selectDevice("00:00:00:00:00:00", persistent = true)
        verify(exactly = 1) { application.startForegroundService(mockIntent) }
        verify(exactly = 1) { application.bindService(mockIntent, any(), any() as Int) }
    }

    @Test
    fun stopsServiceWhenDeselectingDevice() {
        every { intentFactory(application, DeviceService::class.java) } returns mockk()

        val viewModel = OpenSCQ30RootViewModel(
            session = mockk(relaxed = true),
            quickPresetSlotDao = mockk(relaxed = true),
            legacyEqualizerProfileDao = mockk(relaxed = true),
            featuredSettingSlotDao = mockk(relaxed = true),
            intentFactory = intentFactory,
            application = application,
            version2BreakingChangesMessage = mockk(),
        )
        viewModel.stopDeviceService()
        verify(exactly = 1) { application.stopService(any()) }
    }
}

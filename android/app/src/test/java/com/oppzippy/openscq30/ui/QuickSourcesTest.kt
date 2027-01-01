package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickSourcesTest {
    @Test fun slotsDoNotJumpWhenTheMiddleSourceChanges() {
        assertEquals(listOf("a", "d", "c"), quickSlots(listOf("a", "b", "c"), listOf("d", "a", "c", "e")))
        assertEquals(listOf("a", "c"), quickSlots(listOf("a", "b", "c"), listOf("c", "a")))
        assertEquals(listOf("a", "b", "c"), quickSlots(emptyList(), listOf("a", "b", "c", "d")))
    }

    @Test fun neverGuessWhichActiveSourceToRelease() {
        val state = QuickSources(listOf("a", "b", "c"), listOf("a", "b"), emptyMap(), null)
        assertTrue(state.ambiguous)
        assertEquals("b", state.copy(pin = "b").keep)
        assertEquals("a", state.copy(active = listOf("a")).keep)
        assertEquals(listOf("c"), state.targets)
    }

    @Test fun audioRoutingPreconditions() {
        fun next(
            permission: Boolean = true,
            state: Int = BluetoothAdapter.STATE_ON,
            bond: Int = BluetoothDevice.BOND_BONDED,
            linked: Boolean = false,
            modern: Boolean = true,
        ) = audioStep(permission, state, bond, linked, modern)
        assertEquals(AudioStep.PERMISSION, next(permission = false))
        assertEquals(AudioStep.SETTINGS, next(state = BluetoothAdapter.STATE_OFF))
        assertEquals(AudioStep.WAIT, next(state = BluetoothAdapter.STATE_TURNING_ON))
        assertEquals(AudioStep.WAIT, next(bond = BluetoothDevice.BOND_BONDING))
        assertEquals(AudioStep.PAIR, next(bond = BluetoothDevice.BOND_NONE))
        assertEquals(AudioStep.OPEN, next(linked = true, modern = false))
        assertEquals(AudioStep.SETTINGS, next(modern = false))
        assertEquals(AudioStep.DIRECT, next())
    }
}

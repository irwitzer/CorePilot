package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.ui.deviceselection.RenameStep
import com.oppzippy.openscq30.ui.deviceselection.renameStep
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceNamesTest {
    @Test
    fun nicknameLimitKeepsSupplementaryCharactersIntact() {
        val name = "X".repeat(35) + "🎧"
        assertEquals(name, limitDeviceName(name + "B"))
        assertEquals("Gerät", limitDeviceName("Gerät"))
    }

    @Test
    fun renameDependsOnAndroidAndAssociationOnly() {
        assertEquals(RenameStep.SETTINGS, renameStep(30, true, true))
        assertEquals(RenameStep.SETTINGS, renameStep(34, false, false))
        assertEquals(RenameStep.ASSOCIATE, renameStep(31, true, false))
        assertEquals(RenameStep.WRITE, renameStep(34, true, true))
        assertEquals(RenameStep.WRITE, renameStep(37, true, true))
    }
}

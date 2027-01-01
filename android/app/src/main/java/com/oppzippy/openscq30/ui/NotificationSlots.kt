package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.room.AppDatabase

private val slotTables = mapOf("QuickPresetSlot" to "name", "FeaturedSettingSlot" to "settingId")

internal fun slotOwner(model: String, address: String) = "$model/${address.uppercase()}"

// Older builds stored one set of notification slots per model. Keep the existing
// primary key and split the rows once, while all original owners are known.
// A re-run after restore must never replace a device's explicit selection.
internal fun AppDatabase.scopeSlots(devices: List<PairedDevice>) {
    val owners = devices.filterNot { it.isDemo }.groupBy { it.model }
    if (owners.isEmpty()) return
    val db = openHelper.writableDatabase
    runInTransaction {
        for ((table, column) in slotTables) {
            val shared = db.query("SELECT DISTINCT deviceModel FROM $table WHERE instr(deviceModel, '/') = 0").use {
                buildList { while (it.moveToNext()) add(it.getString(0)) }
            }
            for (model in shared) {
                val peers = owners[model] ?: continue
                for (peer in peers) {
                    db.execSQL(
                        "INSERT OR IGNORE INTO $table (deviceModel,slotIndex,$column) " +
                            "SELECT ?,slotIndex,$column FROM $table WHERE deviceModel=?",
                        arrayOf(slotOwner(model, peer.macAddress), model),
                    )
                }
                db.execSQL("DELETE FROM $table WHERE deviceModel=?", arrayOf(model))
            }
        }
    }
}

internal fun AppDatabase.removeSlots(device: PairedDevice) {
    val owner = slotOwner(device.model, device.macAddress)
    runInTransaction {
        for (table in slotTables.keys) {
            openHelper.writableDatabase.execSQL("DELETE FROM $table WHERE deviceModel=?", arrayOf(owner))
        }
    }
}

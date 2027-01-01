package com.oppzippy.openscq30.ui.settings

import android.bluetooth.BluetoothAdapter
import org.json.JSONArray
import org.json.JSONObject

internal data class ImportDevice(val address: String, val label: String, val matched: Boolean)
internal data class RestorePlan(val devices: List<ImportDevice>, val payload: String)

internal fun JSONArray.keepRows(keep: (Int) -> Boolean) = JSONArray().also { result ->
    for (i in 0 until length()) if (keep(i)) result.put(get(i))
}

// Compare addresses, not labels. Two products of the same model can share the
// same Bluetooth name. Never initiate pairing or restore persisted URI grants.
internal fun planRestore(data: String, bonded: Set<String>, modelLabel: (String) -> String = { it }): RestorePlan {
    val root = JSONObject(data)
    val native = JSONObject(root.getString("native"))
    val pilot = root.getJSONObject("pilot")
    val products = native.getJSONArray("devices")
    val basics = pilot.optJSONArray("basic") ?: JSONArray()
    val entries = mutableListOf<ImportDevice>()
    val models = mutableSetOf<String>()
    fun include(address: String, model: String): Boolean {
        val id = address.uppercase()
        require(BluetoothAdapter.checkBluetoothAddress(id) && entries.none { it.address == id })
        val label = pilot.optString("name-$id").ifBlank {
            pilot.optString("basic-$id").ifBlank {
                if (model == "Bluetooth") {
                    model
                } else {
                    modelLabel(model)
                }
            }
        }
        entries.add(ImportDevice(id, label, id in bonded))
        return id in bonded
    }
    native.put(
        "devices",
        products.keepRows { i ->
            val item = products.getJSONObject(i)
            val model = item.getString("model")
            include(item.getString("macAddress"), model).also { if (it) models.add(model) }
        },
    )
    pilot.put("basic", basics.keepRows { include(basics.getString(it), "Bluetooth") })
    val keep = entries.filter { it.matched }.mapTo(mutableSetOf()) { it.address }
    for (key in listOf("device_presets", "device_equalizers", "presets", "equalizers")) {
        val list = native.optJSONArray(key) ?: continue
        native.put(
            key,
            list.keepRows {
                val row = list.getJSONArray(it)
                if (key.startsWith("device_")) row.getString(0).uppercase() in keep else row.getString(0) in models
            },
        )
    }
    for (key in listOf("QuickPresetSlot", "FeaturedSettingSlot")) {
        val slots = root.getJSONArray(key)
        root.put(
            key,
            slots.keepRows {
                val owner = slots.getJSONArray(it).getString(0)
                if ('/' in owner) owner.substringAfter('/').uppercase() in keep else owner in models
            },
        )
    }
    for (key in pilot.keys().asSequence().toList()) {
        val device = deviceOwner(key)
        if (device != null && device !in keep) pilot.remove(key)
    }
    if (pilot.optString("last").uppercase() !in keep) pilot.remove("last")
    val order = pilot.optString("devices-order").split(",").filter { it.uppercase() in keep }
    pilot.put("devices-order", order.joinToString(","))
    root.put("native", native.toString())
    return RestorePlan(entries, root.toString())
}

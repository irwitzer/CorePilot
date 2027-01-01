package com.oppzippy.openscq30.ui.deviceselection

import com.oppzippy.openscq30.lib.bindings.deviceModels
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel

private fun normalized(text: String) =
    text.lowercase().filter { it.isLetterOrDigit() || it == '+' }.removePrefix("soundcore")

/** Translate each model once per refresh. An ambiguous alias requires manual selection. */
internal class ModelIndex(models: Map<String, String> = deviceModels().associateWith { translateDeviceModel(it) }) {
    private val byName = models.flatMap { (id, label) ->
        setOf(normalized(id), normalized(label)).map { it to id }
    }.groupBy({ it.first }, { it.second })

    fun match(name: String) = byName[normalized(name)]?.singleOrNull()
}

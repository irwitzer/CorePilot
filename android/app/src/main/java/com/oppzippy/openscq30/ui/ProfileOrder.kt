package com.oppzippy.openscq30.ui

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.json.JSONArray

internal class ProfileOrder(private val prefs: SharedPreferences, address: String, names: List<String>) {
    private val key = "profiles-$address"
    private val hide = "hidden-profiles-$address"
    var all by mutableStateOf(
        runCatching {
            val saved = JSONArray(prefs.getString(key, "[]"))
            ((0 until saved.length()).map(saved::getString).filter { it in names } + names).distinct()
        }.getOrDefault(names),
    )
        private set
    var hidden by mutableStateOf(prefs.getStringSet(hide, null).orEmpty().toSet())
        private set
    val visible get() = all.filterNot(hidden::contains)
    fun place(name: String, target: String, subset: List<String> = all) {
        all = reorderSubset(all, subset, name, target)
        prefs.edit().putString(key, JSONArray(all).toString()).apply()
    }
    fun toggle(name: String) {
        hidden = if (name in hidden) hidden - name else hidden + name
        prefs.edit().putStringSet(hide, hidden).apply()
    }
    fun forget(name: String) {
        all = all - name
        hidden = hidden - name
        prefs.edit().putStringSet(hide, hidden).putString(key, JSONArray(all).toString()).apply()
    }
}

@Composable
internal fun profileOrder(address: String, names: List<String>): ProfileOrder {
    val prefs = pilotPreferences()
    return remember(address, names) { ProfileOrder(prefs, address, names) }
}

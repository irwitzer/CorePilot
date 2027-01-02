package com.oppzippy.openscq30.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// The native device already holds the latest values. Read them once per notification and
// connection, even while the old and new screens are both visible during a transition.
internal class DeviceSnapshot<T>(
    private val revision: StateFlow<Int>,
    private val locale: () -> Locale = { Locale.getDefault() },
    private val read: () -> List<T>,
) : Flow<List<T>> {
    // InformationSetting includes translated values. A language change doesn't
    // trigger a device notification, but the next observer needs fresh labels.
    private var seenLocale: Locale? = null
    private var seen: Int? = null
    private var cached = emptyList<T>()

    @Synchronized
    fun current(): List<T> {
        val version = revision.value
        val currentLocale = locale()
        if (version != seen || currentLocale != seenLocale) {
            cached = read()
            seen = version
            seenLocale = currentLocale
        }
        return cached
    }

    private val updates = revision.map { current() }.distinctUntilChanged()
    override suspend fun collect(collector: kotlinx.coroutines.flow.FlowCollector<List<T>>) = updates.collect(collector)
}

@Composable
internal fun <T> Flow<List<T>>.collectSettings() = collectAsState(
    remember(this) { (this as? DeviceSnapshot<T>)?.current().orEmpty() },
)

package com.oppzippy.openscq30.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.content.getSystemService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.autoconnect.AutoConnectService
import com.oppzippy.openscq30.features.preferences.Preferences
import com.oppzippy.openscq30.ui.theme.ThemeType
import com.oppzippy.openscq30.ui.utils.ToastHandler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: Preferences,
    val archive: SettingsArchive,
    private val toastHandler: ToastHandler,
) : ViewModel() {
    companion object {
        private const val TAG = "SettingsViewModel"
    }

    val autoConnect = preferences.autoConnectFlow
    val theme = preferences.themeFlow
    val dynamicColorEnabled = preferences.dynamicColorFlow

    fun setAutoConnect(value: Boolean) {
        preferences.autoConnect = value
        updateBackgroundService(preferences.backgroundAutoConnect)
    }

    fun setBackground(value: Boolean) {
        preferences.backgroundAutoConnect = value
        updateBackgroundService(value)
    }

    val background get() = preferences.backgroundAutoConnect

    private fun updateBackgroundService(value: Boolean) {
        val intent = Intent(context, AutoConnectService::class.java)
        if (value) {
            context.startService(intent)
        } else {
            context.stopService(intent)
        }
    }

    fun setTheme(theme: ThemeType?) {
        preferences.theme = theme
    }

    fun setDynamicColor(enabled: Boolean) {
        preferences.dynamicColor = enabled
    }

    fun copyLogs() = export(false)
    fun copyLogsUnfiltered() = export(true)

    private fun export(raw: Boolean) {
        viewModelScope.launch {
            try {
                val logs = withContext(Dispatchers.IO) {
                    val args = mutableListOf("logcat", "-d", "--pid=" + android.os.Process.myPid(), "-t", "4000")
                    if (!raw) {
                        val trace = com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.snapshot()
                        if (trace.isNotBlank()) return@withContext trace
                        args.addAll(listOf("OwlSwitchBT:I", "*:S"))
                    }
                    val process = ProcessBuilder(args).start()
                    val data = process.inputStream.bufferedReader().use { it.readText() }
                    check(process.waitFor() == 0)
                    data
                }
                check(logs.isNotBlank())
                val clipboard = checkNotNull(context.getSystemService<ClipboardManager>())
                clipboard.setPrimaryClip(ClipData.newPlainText("OwlSwitch", logs))
                toastHandler.add(context.getString(R.string.pilot_copied), Toast.LENGTH_SHORT)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (ex: Exception) {
                Log.w(TAG, "Log export failed", ex)
                toastHandler.add(context.getString(R.string.pilot_copy_failed), Toast.LENGTH_SHORT)
            }
        }
    }
}

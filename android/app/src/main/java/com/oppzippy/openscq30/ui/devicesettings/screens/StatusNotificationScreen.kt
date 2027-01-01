package com.oppzippy.openscq30.ui.devicesettings.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.translateSettingId
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.tr
import com.oppzippy.openscq30.ui.utils.OptionalSelect
import com.oppzippy.openscq30.ui.utils.PermissionCheck

@Composable
fun StatusNotificationScreen(
    settingIds: List<String>,
    featuredSettingSlots: List<String?>,
    onFeaturedSettingSlotChange: (Int, String?) -> Unit,
    quickPresets: List<String>,
    quickPresetSlots: List<String?>,
    onQuickPresetSlotChange: (Int, String?) -> Unit,
) {
    val context = LocalContext.current
    val inner = @Composable {
        StatusNotificationInner(
            settingIds = settingIds,
            featuredSettingSlots = featuredSettingSlots,
            onFeaturedSettingSlotChange = onFeaturedSettingSlotChange,
            quickPresets = quickPresets,
            quickPresetSlots = quickPresetSlots,
            onQuickPresetSlotChange = onQuickPresetSlotChange,
        )
    }

    // Older android versions don't require any special permission for foreground service notifications
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        PermissionCheck(
            prompt = stringResource(R.string.notification_permission_is_required),
            permission = Manifest.permission.POST_NOTIFICATIONS,
            onPermissionGranted = {
                // Since we may have not had notification permission before this point, we need to resend the
                // notification to ensure it is visible.
                context.sendBroadcast(
                    Intent().apply {
                        action = DeviceService.ACTION_SEND_NOTIFICATION
                        `package` = context.packageName
                    },
                )
            },
        ) {
            inner()
        }
    } else {
        inner()
    }
}

@Composable
private fun StatusNotificationInner(
    settingIds: List<String>,
    featuredSettingSlots: List<String?>,
    onFeaturedSettingSlotChange: (Int, String?) -> Unit,
    quickPresets: List<String>,
    quickPresetSlots: List<String?>,
    onQuickPresetSlotChange: (Int, String?) -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Block {
            Text(tr("Im Benachrichtigungsfeld", "In the notification"), fontWeight = FontWeight.Bold)
            Text(
                tr(
                    "Zeige zwei Gerätewerte direkt in der Android-Benachrichtigung an.",
                    "Show two device readings in the Android notification.",
                ),
                color = dim,
            )
            featuredSettingSlots.forEachIndexed { index, settingId ->
                OptionalSelect(
                    name = stringResource(R.string.featured_setting_x, index + 1),
                    options = settingIds.map { translateSettingId(it) },
                    onSelect = { onFeaturedSettingSlotChange(index, it?.let { settingIds[it] }) },
                    selectedIndex = settingIds.indexOf(settingId),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Block {
            Text(tr("Schnellzugriff", "Quick access"), fontWeight = FontWeight.Bold)
            Text(
                tr("Starte deine Profile, ohne OwlSwitch zu öffnen.", "Apply presets without opening OwlSwitch."),
                color = dim,
            )

            quickPresetSlots.forEachIndexed { index, slot ->
                OptionalSelect(
                    name = stringResource(R.string.quick_preset_slot_x, index + 1),
                    options = quickPresets,
                    onSelect = { onQuickPresetSlotChange(index, it?.let { quickPresets[it] }) },
                    selectedIndex = quickPresets.indexOf(slot),
                )
            }
        }
    }
}

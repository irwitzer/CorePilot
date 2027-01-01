package com.oppzippy.openscq30.ui.deviceselection.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.ConnectionDescriptor
import com.oppzippy.openscq30.ui.deviceselection.components.AddDeviceCard
import com.oppzippy.openscq30.ui.tr
import com.oppzippy.openscq30.ui.utils.LabeledSwitch
import com.oppzippy.openscq30.ui.utils.Loading

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectDeviceForPairingScreen(
    model: String,
    showDemo: Boolean = true,
    isDemoMode: Boolean,
    devices: List<ConnectionDescriptor>?,
    connected: Set<String> = emptySet(),
    onDemoModeChange: (Boolean) -> Unit,
    onDescriptorSelected: (ConnectionDescriptor) -> Unit,
    onBackClick: () -> Unit,
) {
    val confirm = remember { mutableStateOf<ConnectionDescriptor?>(null) }
    confirm.value?.let { choice ->
        AlertDialog(
            onDismissRequest = { confirm.value = null },
            title = { Text(choice.name) },
            text = {
                Text(
                    tr(
                        "Modell manuell zuordnen? Die Kompatibilität ist ungeprüft.",
                        "Assign this profile manually? Compatibility is unverified.",
                    ) +
                        " " +
                        translateDeviceModel(model),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm.value = null
                    onDescriptorSelected(choice)
                }) { Text(tr("Zuordnen", "Assign")) }
            },
            dismissButton = { TextButton(onClick = { confirm.value = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {
                    Text(text = stringResource(id = R.string.select_x, translateDeviceModel(model)))
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back_24px),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        content = { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (showDemo) {
                    item {
                        LabeledSwitch(
                            label = stringResource(R.string.demo_mode),
                            isChecked = isDemoMode,
                            onCheckedChange = { onDemoModeChange(it) },
                        )
                    }
                }
                if (devices != null) {
                    if (devices.isEmpty()) {
                        item {
                            Text(
                                tr(
                                    "Keine passenden Geräte. Prüfe die Bluetooth-Kopplung in Android.",
                                    "No matching devices. Check Bluetooth pairing in Android.",
                                ),
                            )
                        }
                    }
                    items(devices.sortedByDescending { it.macAddress in connected }) { descriptor ->
                        AddDeviceCard(
                            modifier = Modifier.clickable {
                                if (isDemoMode) {
                                    onDescriptorSelected(descriptor)
                                } else {
                                    confirm.value =
                                        descriptor
                                }
                            },
                            name = descriptor.name,
                            macAddress = descriptor.macAddress,
                            connected = descriptor.macAddress in connected,
                        )
                    }
                } else {
                    item {
                        Loading()
                    }
                }
            }
        },
    )
}

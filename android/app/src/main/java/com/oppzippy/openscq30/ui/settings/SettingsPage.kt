package com.oppzippy.openscq30.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.oppzippy.openscq30.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(onBackClick: () -> Unit) {
    val archive = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    androidx.activity.compose.BackHandler(archive.value) { archive.value = false }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {
                    Text(
                        if (archive.value) {
                            com.oppzippy.openscq30.ui.tr("Sicherung & Wiederherstellung", "Backup & restore")
                        } else {
                            stringResource(id = R.string.settings)
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (archive.value) archive.value = false else onBackClick() }) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back_24px),
                            contentDescription = stringResource(id = R.string.back),
                        )
                    }
                },
            )
        },
        content = { innerPadding ->
            Box(Modifier.padding(innerPadding)) {
                com.oppzippy.openscq30.ui.PageMotion(
                    com.oppzippy.openscq30.ui.PilotTab.Devices,
                    if (archive.value) "archive" else "app",
                ) { _, page ->
                    Settings(archiveOpen = page == "archive", openArchive = { archive.value = true })
                }
            }
        },
    )
}

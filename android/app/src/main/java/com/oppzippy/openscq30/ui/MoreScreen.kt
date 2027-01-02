package com.oppzippy.openscq30.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.oppzippy.openscq30.lib.bindings.translateCategoryId
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.BasicDetails
import com.oppzippy.openscq30.ui.settings.Settings
import com.oppzippy.openscq30.ui.settings.SettingsViewModel
import com.oppzippy.openscq30.ui.theme.ThemeType

internal val morePages = setOf("app", "archive", "appearance", "sources", "cards", "basicInfo")

private fun moreTitle(page: String) = when (page) {
    "app" -> tr("App-Einstellungen", "App settings")
    "archive" -> tr("Sicherung & Wiederherstellung", "Backup & restore")
    "appearance" -> tr("Erscheinungsbild", "Appearance")
    "sources" -> tr("Quellengeräte", "Source devices")
    "cards" -> tr("Steuerkarten bearbeiten", "Edit control cards")
    "basicInfo", "deviceInformation" -> tr("Akku & Details", "Battery & details")
    "miscellaneous" -> tr("Automatik & Töne", "Automation & sounds")
    "buttonConfiguration" -> tr("Tastenbelegung", "Button controls")
    "profiles" -> tr("Schnellprofile", "Quick presets")
    "info" -> tr("Über OwlSwitch", "About OwlSwitch")
    else -> translateCategoryId(page)
}

@Composable
private fun Section(text: String) {
    Text(
        text,
        Modifier.padding(start = 5.dp, top = 7.dp),
        color = blue,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )
}

@Composable
internal fun SelectedProduct(entry: AudioEntry, carousel: DeviceCarousel?, status: String, tag: String) {
    Column(
        Modifier.fillMaxWidth().background(tint.copy(alpha = .46f), RoundedCornerShape(17.dp))
            .cycle(carousel).testTag(tag).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Crossfade(
                entry to status,
                animationSpec = tween(155),
                modifier = Modifier.weight(1f),
            ) { (device, description) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProductArt(device.artwork(), Modifier.width(78.dp).height(66.dp), thumbnail = true)
                    Column {
                        Text(device.alias, color = ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            description,
                            color = blue,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            DeviceDots(carousel)
        }
    }
}

internal fun productStatus(demo: Boolean, media: Boolean, controls: Boolean) = when {
    demo -> "Demo"
    media && controls -> tr("Audio und Steuerung", "Audio and controls")
    media -> tr("Audio verbunden", "Audio connected")
    controls -> tr("Steuerung verbunden", "Controls connected")
    else -> tr("Nicht verbunden", "Disconnected")
}

@Composable
internal fun MoreHome(
    scroll: ScrollState,
    entry: AudioEntry?,
    manager: DeviceSettingsManager?,
    carousel: DeviceCarousel?,
    media: Boolean,
    demo: Boolean,
    open: (String) -> Unit,
) {
    @Composable
    fun item(icon: String, page: String) {
        ActionRow(icon, moreTitle(page)) { open(page) }
    }
    Column(
        Modifier.verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(PilotTab.More.title, Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(owlSwitchLabel, Modifier.testTag("app-version"), color = mint, fontSize = 14.sp)
        }
        Block {
            item("gear", "app")
            item("sun", "appearance")
            item("save", "archive")
        }
        Section(tr("Geräteübergreifend", "Shared across devices"))
        Block { item("devices", "sources") }
        if (entry != null) {
            Section(tr("Geräteeinstellungen", "Device settings"))
            Block {
                SelectedProduct(entry, carousel, productStatus(demo, media, manager != null), "more-device")
                if (manager != null) {
                    val categories by manager.categoryIdsFlow.collectSettings()
                    if (manager.cards(categories).isNotEmpty()) item("tune", "cards")
                    val rows = mapOf(
                        "deviceInformation" to "info",
                        "miscellaneous" to "clock",
                        "buttonConfiguration" to "tap",
                    )
                    rows.forEach { (id, icon) -> if (id in categories) item(icon, id) }
                    if (pilotPreferences().experiment(LAB_PRESETS)) item("star", "profiles")
                    categories.distinct().filterNot {
                        it in rows || it in setOf("dualConnections", "equalizerImportExport", "equalizer", "soundModes")
                    }.forEach { item("list", it) }
                } else {
                    if (basicCards(entry.name).isNotEmpty()) item("tune", "cards")
                    item("info", "basicInfo")
                }
            }
        }
        Block { item("info", "info") }
    }
}

@Composable
internal fun MorePage(
    page: String,
    settings: SettingsViewModel,
    dark: Boolean,
    accent: Accent,
    entry: AudioEntry?,
    manager: DeviceSettingsManager?,
    onAccent: (Accent) -> Unit,
    back: () -> Unit,
) {
    val backLabel = tr("Zurück", "Back")
    if (page == "basicInfo" && entry != null) {
        BasicDetails(entry, true, back, registered = entry.model != null)
        return
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = back,
                modifier = Modifier.semantics {
                    contentDescription = backLabel
                },
            ) { Glyph("back") }
            Text(moreTitle(page), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            if (page == "cards" || page == "sources") {
                androidx.compose.material3.TextButton(onClick = back) { Text(tr("Fertig", "Done")) }
            }
        }
        when (page) {
            "app" -> Settings(settings)

            "archive" -> Settings(settings, archiveOpen = true)

            "appearance" -> {
                val theme by settings.theme.collectAsState()
                val dynamic by settings.dynamicColorEnabled.collectAsState()
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Block {
                        Appearance(dark, accent, preview = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                ProductArt(
                                    entry?.artwork() ?: com.oppzippy.openscq30.R.drawable.sport_x20,
                                    Modifier.height(88.dp).fillMaxWidth(),
                                )
                                Text(
                                    entry?.alias ?: "Sport X20",
                                    color = ink,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Text(tr("Vorschau", "Preview"), color = blue, fontSize = 13.sp)
                            }
                        }, onAccent = onAccent)
                    }
                    Block {
                        val themes = listOf(null, ThemeType.Light, ThemeType.Dark)
                        Text(tr("Design", "Theme"), fontWeight = FontWeight.Bold)
                        Strip(listOf("System", tr("Hell", "Light"), tr("Dunkel", "Dark")), themes.indexOf(theme)) {
                            settings.setTheme(themes[it])
                        }
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            PilotToggle(
                                tr("Systemfarben in Detailansichten", "System colors in detail views"),
                                dynamic,
                                settings::setDynamicColor,
                            )
                        }
                    }
                }
            }

            "sources" -> SourceEditor()

            "cards" -> if (entry != null) {
                val cards = if (manager != null) {
                    val categories by manager.categoryIdsFlow.collectSettings()
                    manager.cards(categories)
                } else {
                    basicCards(entry.name)
                }
                androidx.compose.runtime.key(entry.address) { DashboardEditor(entry.address, entry.alias, cards) }
            }
        }
    }
}

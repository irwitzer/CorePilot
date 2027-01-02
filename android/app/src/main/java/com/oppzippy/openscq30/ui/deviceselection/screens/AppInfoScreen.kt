package com.oppzippy.openscq30.ui.deviceselection.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.mint
import com.oppzippy.openscq30.ui.owlSwitchLabel
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UPSTREAM = "https://github.com/Oppzippy/OpenSCQ30"
private const val SPONSORS = "https://github.com/sponsors/Oppzippy"
private const val PROJECT = "https://github.com/irwitzer/OwlSwitch"

@Composable
fun AppInfoScreen(onBackClick: () -> Unit) {
    var page by rememberSaveable { mutableStateOf("") }
    val browser = LocalUriHandler.current
    val context = LocalContext.current
    fun open(url: String) {
        try {
            browser.openUri(url)
        } catch (_: IllegalArgumentException) {
            android.widget.Toast.makeText(context, url, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    fun back() {
        if (page.isEmpty()) onBackClick() else page = ""
    }
    BackHandler(onBack = ::back)
    val overview = rememberLazyListState()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 680.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = ::back) {
                Glyph("back")
                Text(tr("Zurück", "Back"))
            }
            Text(
                when (page) {
                    "gpl-3.0" -> "GNU GPL v3"
                    "components" -> tr("Komponenten", "Components")
                    "notices" -> tr("Lizenztexte", "License texts")
                    else -> tr("Über OwlSwitch", "About OwlSwitch")
                },
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
            )
        }
        when (page) {
            "gpl-3.0", "components", "notices" -> LegalText(page)

            else -> LazyColumn(
                state = overview,
                modifier = Modifier.testTag("about-list").widthIn(max = 680.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                item {
                    Block {
                        Text("$owlSwitchLabel · Beta", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = mint)
                        Text(
                            tr(
                                "Android 17 empfohlen. Ab Android 8.0 nutzbar. Auf älteren Geräten habe ich einzelne Funktionen getestet. Direktes Verbinden über die App erfordert Android 17 oder neuer.",
                                "Android 17 recommended. Requires Android 8.0 or later. I’ve tested selected features on older devices. Connecting directly from the app requires Android 17 or later.",
                            ),
                        )
                        Text(tr("Sprachen · Deutsch und Englisch", "Languages · English and German"))
                        Text(
                            tr(
                                "OwlSwitch ist eine quelloffene Android-App zur Steuerung von Bluetooth-Audiogeräten. Du kannst das Projekt auf GitHub forken und selbst weiterentwickeln.",
                                "OwlSwitch is an open-source Android app for controlling Bluetooth audio devices. You can fork the project on GitHub and build on it.",
                            ),
                        )
                        ActionRow("code", tr("Quellcode auf GitHub", "Source code on GitHub")) { open(PROJECT) }
                        Text(
                            tr(
                                "Ich entwickle OwlSwitch als Lernprojekt für meine eigenen Geräte. Fehlermeldungen zur App sind willkommen. Bitte hab Verständnis dafür, dass ich nicht für jeden Fehler eine Lösung oder einen Zeitrahmen zusagen kann.",
                                "I develop OwlSwitch as a learning project for my own devices. I welcome app bug reports. Please understand that I can’t promise a fix or a timeline for every issue.",
                            ),
                        )
                        SectionTitle(tr("Feedback", "Feedback"))
                        val clipboard = androidx.compose.ui.platform.LocalClipboard.current
                        val scope = androidx.compose.runtime.rememberCoroutineScope()
                        val report = listOf(
                            owlSwitchLabel + " · Android " + android.os.Build.VERSION.RELEASE,
                            tr("Schritte zum Nachstellen", "Steps to reproduce"),
                            tr("Erwartetes Ergebnis", "Expected result"),
                            tr("Tatsächliches Ergebnis", "Actual result"),
                        ).joinToString("\n\n")
                        ActionRow("list", tr("Feedback-Vorlage kopieren", "Copy feedback template")) {
                            scope.launch {
                                clipboard.setClipEntry(
                                    androidx.compose.ui.platform.ClipEntry(
                                        android.content.ClipData.newPlainText("OwlSwitch", report),
                                    ),
                                )
                            }
                        }
                        Text(
                            tr(
                                "Nur App- und Android-Version, ohne Protokolle oder Geräteadressen.",
                                "App and Android versions only, without logs or device addresses.",
                            ),
                            color = dim,
                            fontSize = 13.sp,
                        )
                        ActionRow("bug", tr("Fehler in OwlSwitch melden", "Report an OwlSwitch bug")) {
                            open("$PROJECT/issues")
                        }
                    }
                }
                item {
                    Block {
                        SectionTitle(tr("Geräteunterstützung", "Device support"))
                        Text(
                            tr(
                                "OwlSwitch unterstützt Geräte, die ich selbst besitze und testen kann, sowie Modelle aus OpenSCQ30. Für Geräte, die ich nicht selbst testen kann, nehme ich hier keine Pull Requests an.",
                                "OwlSwitch supports devices I own and can test, as well as models supported by OpenSCQ30. I don’t accept pull requests here for devices I can’t test myself.",
                            ),
                        )
                        Text(
                            tr(
                                "Das unabhängige Projekt OpenSCQ30 pflegt und erweitert die Unterstützung für Soundcore-Geräte. Ich bin an seiner Entwicklung nicht beteiligt. Bitte melde gerätespezifische Fehler und neue Erkenntnisse zu Bluetooth-Protokollen direkt dort.",
                                "The independent OpenSCQ30 project maintains and extends support for Soundcore devices. I’m not involved in its development. Please report device-specific issues and share Bluetooth protocol findings directly with OpenSCQ30.",
                            ),
                        )
                        Text(
                            tr(
                                "OwlSwitch bietet bewusst nur einen Teil der Funktionen von OpenSCQ30. Weitere Funktionen für kompatible Geräte findest du in der App von Kyle Scheuing.",
                                "OwlSwitch intentionally supports a subset of OpenSCQ30 features. For more controls on compatible devices, try Kyle Scheuing’s OpenSCQ30 app.",
                            ),
                        )
                        ActionRow("bt", tr("OpenSCQ30 auf GitHub", "OpenSCQ30 on GitHub")) { open(UPSTREAM) }
                    }
                }
                item {
                    Block {
                        SectionTitle(tr("Dank und Unterstützung", "Acknowledgments and support"))
                        Text(
                            tr(
                                "Vielen Dank an Kyle Scheuing und alle Mitwirkenden von OpenSCQ30 für die Analyse der Bluetooth-Befehle und die kontinuierliche Pflege der Gerätesteuerung. Ihre Arbeit bildet die Grundlage für die Android-Oberfläche von OwlSwitch.",
                                "Thank you to Kyle Scheuing and all OpenSCQ30 contributors for documenting Bluetooth commands and maintaining the device controls that power the OwlSwitch interface.",
                            ),
                        )
                        Text(
                            tr(
                                "Wenn dir OwlSwitch gefällt, unterstütze bitte Kyle Scheuing direkt über GitHub Sponsors. Auch ein kleiner monatlicher Beitrag hilft bei der Weiterentwicklung von OpenSCQ30. Ich selbst erhalte davon keinen Anteil.",
                                "If you enjoy OwlSwitch, please sponsor Kyle Scheuing directly on GitHub Sponsors. Even a small monthly contribution helps sustain OpenSCQ30. I receive no share of these contributions.",
                            ),
                        )
                        ActionRow("star", tr("Kyle auf GitHub unterstützen", "Sponsor Kyle on GitHub")) {
                            open(SPONSORS)
                        }
                    }
                }
                item {
                    Block {
                        SectionTitle(tr("Lizenzen", "Licenses"))
                        Text("OpenSCQ30 © Kyle Scheuing", color = dim)
                        Text(
                            tr(
                                "OwlSwitch steht unter der GNU General Public License, Version 3 oder später. Die Software wird ohne Gewährleistung bereitgestellt.",
                                "OwlSwitch is licensed under the GNU General Public License, version 3 or later. The software is provided without warranty.",
                            ),
                        )
                        ActionRow("list", tr("GNU GPL v3 · Originaltext", "GNU GPL v3 · Full text")) {
                            page = "gpl-3.0"
                        }
                        ActionRow("list", tr("Komponenten und Lizenzen", "Components and licenses")) {
                            page = "components"
                        }
                        ActionRow("list", tr("Lizenztexte Dritter", "Third-party notices")) { page = "notices" }
                    }
                }
                item {
                    Text(
                        owlSwitchLabel,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        color = dim,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(label: String) {
    Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun LegalText(document: String) {
    val context = LocalContext.current
    val paragraphs by produceState<List<String>>(emptyList(), document) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("legal/$document.txt").bufferedReader().use {
                it.readText().replace("\r\n", "\n").trim().split("\n\n")
            }
        }
    }
    SelectionContainer(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(paragraphs) { Text(it, fontSize = 14.sp) }
        }
    }
}

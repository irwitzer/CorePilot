package com.oppzippy.openscq30.ui.deviceselection.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.mint
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val UPSTREAM = "https://github.com/Oppzippy/OpenSCQ30"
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
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = ::back) {
                Glyph("back")
                Text(tr("Zurück", "Back"))
            }
            Text(
                when (page) {
                    "thanks" -> tr("Danksagung", "Acknowledgements")
                    "gpl-3.0" -> "GNU GPL v3"
                    "components" -> tr("Komponenten", "Components")
                    "notices" -> tr("Lizenztexte", "License texts")
                    else -> tr("Info & Lizenzen", "About & licenses")
                },
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
            )
        }
        when (page) {
            "thanks" -> Thanks { open("https://github.com/sponsors/Oppzippy") }

            "gpl-3.0", "components", "notices" -> LegalText(page)

            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Block {
                        Text("OwlSwitch · GNU GPL v3+", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("OpenSCQ30 © Kyle Scheuing", color = mint)
                        Text(
                            tr(
                                "OwlSwitch baut auf OpenSCQ30 auf. Kyle Scheuing und die Mitwirkenden haben die Grundlagen der Gerätesteuerung geschaffen. Ich gestalte darauf aufbauend die Bedienung und ergänze Funktionen für meine Geräte.",
                                "OwlSwitch builds on OpenSCQ30. Kyle Scheuing and the contributors created the foundations of device control. I design the interface and add features for the devices I use.",
                            ),
                        )
                        Text(
                            tr(
                                "Du darfst das Programm nach der GNU GPL Version 3 oder einer späteren Version weitergeben und verändern. Es kommt ohne Gewährleistung, auch für die Eignung für einen bestimmten Zweck. Maßgeblich ist der englische Lizenztext.",
                                "You may redistribute and modify this program under the GNU GPL version 3 or later. It comes without warranty, including merchantability or fitness for a particular purpose. See the full license for the terms.",
                            ),
                            color = dim,
                        )
                        ActionRow("list", tr("GNU GPL v3 · Originaltext", "GNU GPL v3 · Full text")) {
                            page = "gpl-3.0"
                        }
                        ActionRow("list", tr("Komponenten und Lizenzen", "Components and licenses")) {
                            page =
                                "components"
                        }
                        ActionRow("list", tr("Lizenztexte Dritter", "Third-party notices")) { page = "notices" }
                        ActionRow("info", tr("GNU · Übersetzungen", "GNU · Translations")) {
                            open("https://www.gnu.org/licenses/translations.html")
                        }
                        ActionRow("info", tr("Quellcode · OwlSwitch", "OwlSwitch source")) { open(PROJECT) }
                    }
                }
                item {
                    Block {
                        Text(tr("Rückmeldungen", "Feedback"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            tr(
                                "Ich entwickle OwlSwitch für mich. Wenn dir die App auch Freude macht, freut mich das sehr. Eigene Unterstützung ergänze ich nur für Geräte, die ich selbst besitze oder ausführlich testen kann. Außerdem übernehme ich Modelle, die OpenSCQ30 geprüft und aufgenommen hat.",
                                "I build OwlSwitch for my own use. If you enjoy it too, that makes me happy. I add support directly only for devices I own or can test thoroughly. I also include models tested and accepted by OpenSCQ30.",
                            ),
                        )
                        ActionRow("info", tr("Fehler in OwlSwitch melden", "Report an OwlSwitch issue")) {
                            open("$PROJECT/issues")
                        }
                        Text(
                            tr(
                                "Bitte teile Erkenntnisse zu Bluetooth-Befehlen, Gerätefehler und Beiträge für neue Modelle direkt mit OpenSCQ30. Für Geräte, die ich nicht testen kann, nehme ich hier keine Pull Requests an.",
                                "Please share Bluetooth findings, device issues and pull requests for new models directly with OpenSCQ30. I cannot accept pull requests here for devices I cannot test.",
                            ),
                        )
                        ActionRow("bt", tr("Gerätebeiträge · OpenSCQ30", "Device contributions · OpenSCQ30")) {
                            open(UPSTREAM)
                        }
                        ActionRow("star", tr("Danksagung & Unterstützung", "Thanks & support")) { page = "thanks" }
                    }
                }
            }
        }
    }
}

@Composable
private fun Thanks(support: () -> Unit) {
    LazyColumn {
        item {
            Block {
                Text(
                    tr("Danke, Kyle.", "Thank you, Kyle."),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = mint,
                )
                Text(
                    tr(
                        "Wenn ich morgens meine Kopfhörer aufsetze und mit einem Tipp die Quelle wechsle, merke ich kaum, wie viel Arbeit in diesem einen Moment steckt. Dass ich diese Oberfläche überhaupt bauen konnte, verdanke ich vor allem Kyle Scheuing und den Menschen hinter OpenSCQ30.",
                        "When I put on my headphones in the morning and switch sources with a tap, it’s easy to miss the work behind that moment. I could build this interface because Kyle Scheuing and the people behind OpenSCQ30 shared their work.",
                    ),
                )
                Text(
                    tr(
                        "Danke für jede geduldig geprüfte Geräteantwort, für jeden Test mit einem weiteren Kopfhörer und für die Zeit, die ihr euch für andere nehmt. Ihr habt euer Wissen offen geteilt. Davon lerne ich noch immer.",
                        "Thank you for patiently checking each device response, for testing one more pair of headphones, and for taking time to help others. You have shared your knowledge openly, and I’m still learning from you.",
                    ),
                )
                Text(
                    tr(
                        "Wenn dir OwlSwitch den Alltag erleichtert und du etwas zurückgeben möchtest, unterstütze bitte Kyle direkt bei GitHub Sponsors. Schon ein kleiner monatlicher Beitrag hilft, diese Arbeit weiterzuführen. Ich selbst erhalte davon nichts. Von Herzen danke!",
                        "If OwlSwitch makes your day a little easier and you’d like to give something back, please support Kyle directly on GitHub Sponsors. Even a small monthly contribution helps keep this work going. I receive none of it. Thank you from the bottom of my heart.",
                    ),
                )
                ActionRow("star", tr("Kyle auf GitHub unterstützen", "Support Kyle on GitHub"), go = support)
            }
        }
    }
}

@Composable
private fun LegalText(document: String) {
    val context = LocalContext.current
    val paragraphs by produceState<List<String>>(emptyList(), document) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("legal/$document.txt").bufferedReader().use { it.readText().trim().split("\n\n") }
        }
    }
    SelectionContainer {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(paragraphs) { Text(it, fontSize = 14.sp) }
        }
    }
}

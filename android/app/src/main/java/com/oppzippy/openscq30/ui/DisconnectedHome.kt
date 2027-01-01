package com.oppzippy.openscq30.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.PairedDevice

internal fun savedAudio(devices: List<PairedDevice>, last: String?) =
    devices.filterNot { it.isDemo }.sortedByDescending { it.macAddress == last }

@Composable
internal fun DisconnectedHome(
    devices: List<PairedDevice>?,
    sound: Boolean,
    connect: (PairedDevice) -> Unit,
    add: () -> Unit,
    demo: () -> Unit,
    audio: Set<String> = emptySet(),
    failed: String? = null,
    reachable: Set<String> = audio,
) {
    val prefs = pilotPreferences()
    val saved = savedAudio(devices.orEmpty(), prefs.getString("last", null))
    val counts = saved.groupingBy { it.model }.eachCount()
    val dark = base.luminance() < .5f
    val sky = prefs.option("sky", Sky.Ocean)
    val art = prefs.graphic()
    val fade = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, base))
    Column(
        Modifier.fillMaxSize().background(base)
            .verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val hasAudio = saved.any { it.macAddress.uppercase() in audio }
        Column(
            Modifier.fillMaxWidth().background(sky.gradient(dark)).background(fade).padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(owlSwitchLabel, color = ink, fontWeight = FontWeight.Bold, fontSize = 26.sp)
            Box(Modifier.fillMaxWidth().height(162.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(142.dp).artwork(art, dark, sky))
                Box(
                    Modifier.size(118.dp).background(blue.copy(alpha = .14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(104.dp).background(base, CircleShape), contentAlignment = Alignment.Center) {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(com.oppzippy.openscq30.R.drawable.pilot_owl),
                            null,
                            Modifier.size(94.dp).background(Color(prefs.accent().night), CircleShape),
                        )
                    }
                }
            }
        }
        if (!hasAudio) {
            Text(
                when {
                    sound -> tr(
                        "Verbinde dein Gerät, um den Klang anzupassen.",
                        "Connect your device to adjust its sound.",
                    )

                    saved.isEmpty() -> tr(
                        "Füge deine Kopfhörer oder deinen Lautsprecher hinzu.",
                        "Add your headphones or speaker.",
                    )

                    else -> tr(
                        "Mit welchem Gerät möchtest du dich verbinden?",
                        "Which device would you like to connect to?",
                    )
                },
                Modifier.padding(horizontal = 32.dp),
                textAlign = TextAlign.Center,
                color = dim,
                fontSize = 16.sp,
            )
        }
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            saved.forEach { device ->
                val model = translateDeviceModel(device.model).removePrefix("Soundcore ")
                val alias = prefs.getString("name-" + device.macAddress, null)
                    ?: com.oppzippy.openscq30.ui.deviceselection.androidName(device.macAddress)
                val duplicate = counts.getValue(device.model) > 1
                val subtitle = when {
                    failed == device.macAddress -> tr("Steuerung fehlgeschlagen", "Controls unavailable")

                    device.macAddress.uppercase() in audio -> tr("Audio verbunden", "Audio connected")

                    device.macAddress.uppercase() in reachable -> tr(
                        "Nur für Anrufe verbunden",
                        "Connected for calls only",
                    )

                    duplicate -> model + " · •• " + device.macAddress.takeLast(5)

                    alias != null -> model

                    else -> "Soundcore"
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(paper)
                        .clickable { connect(device) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(54.dp).background(tint, RoundedCornerShape(17.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val image = productImage(device.model)
                        if (image != null) {
                            Image(painterResource(image), null, Modifier.size(47.dp))
                        } else {
                            Glyph(
                                if (device.model in
                                    listOf("SoundcoreA3116", "SoundcoreA3118", "SoundcoreA31B1")
                                ) {
                                    "speaker"
                                } else {
                                    "phones"
                                },
                                blue,
                                28,
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            alias ?: model,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(subtitle, color = dim, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        when {
                            failed == device.macAddress && device.macAddress.uppercase() in reachable -> tr(
                                "Basisansicht",
                                "Basic view",
                            )

                            device.macAddress.uppercase() in reachable -> tr("Steuern", "Controls")

                            else -> tr("Verbinden", "Connect")
                        },
                        color = blue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Button(
                onClick = add,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Glyph("plus", MaterialTheme.colorScheme.onPrimary, 20)
                Text(
                    tr("Gerät hinzufügen", "Add device"),
                    Modifier.padding(start = 8.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }
            if (saved.isEmpty()) {
                Text(
                    tr(
                        "Schon per Bluetooth gekoppelt? Erlaube OwlSwitch den Zugriff und wähle dein Modell aus.",
                        "Already paired? Allow Bluetooth access and choose your model.",
                    ),
                    Modifier.padding(horizontal = 15.dp),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = dim,
                )
            }
        }
        Spacer(Modifier.weight(1f).heightIn(min = 18.dp))
        if (prefs.getBoolean("show-demo", true) && devices != null) {
            Column(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(tint).clickable(onClick = demo).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Glyph("play", blue, 19)
                    Text(
                        tr("Demo starten", "Start demo"),
                        color = blue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
                Text(
                    tr("Sport X20 ohne Kopfhörer ausprobieren", "Try Sport X20 without headphones"),
                    color = dim,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

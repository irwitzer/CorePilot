package com.oppzippy.openscq30.ui.deviceselection.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.ui.paper
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.tint

@Composable
fun ConnectToDeviceCard(
    modifier: Modifier = Modifier,
    name: String,
    model: String,
    macAddress: String,
    isDemo: Boolean,
) {
    val alias = pilotPreferences().getString("name-$macAddress", null)
    DeviceCardContainer(
        modifier,
        icon = { DeviceModelIcon(Modifier.size(50.dp), model) },
    ) {
        Text(alias ?: name, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (alias != null) {
                    name
                } else if (isDemo) {
                    "CorePilot"
                } else {
                    "•• " + macAddress.takeLast(5)
                },
            )
            if (isDemo) {
                Text(text = stringResource(R.string.demo))
            }
        }
    }
}

@Composable
fun AddDeviceModelCard(modifier: Modifier = Modifier, name: String, model: String) {
    DeviceCardContainer(
        modifier,
        icon = { DeviceModelIcon(Modifier.size(50.dp), model) },
    ) {
        Text(name)
        Spacer(Modifier.height(4.dp))
        Text(model.removePrefix("Soundcore"), color = com.oppzippy.openscq30.ui.dim)
    }
}

@Composable
fun AddDeviceCard(modifier: Modifier = Modifier, name: String, macAddress: String, connected: Boolean = false) {
    DeviceCardContainer(
        modifier,
        icon = {
            Icon(
                modifier = Modifier.size(50.dp),
                painter = painterResource(R.drawable.bluetooth_24px),
                contentDescription = null,
            )
        },
    ) {
        Text(name)
        Spacer(Modifier.height(4.dp))
        if (connected) Text("●  Verbunden", color = com.oppzippy.openscq30.ui.mint)
        Text("•• " + macAddress.takeLast(5), color = com.oppzippy.openscq30.ui.dim)
    }
}

@Composable
private fun DeviceCardContainer(
    modifier: Modifier,
    icon: @Composable (modifier: Modifier) -> Unit,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .then(modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = paper,
        ),
    ) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(80.dp)
                    .fillMaxHeight()
                    .background(tint),
                contentAlignment = Alignment.Center,
            ) {
                icon(Modifier.size(50.dp))
            }
            Column(Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun DeviceModelIcon(modifier: Modifier, model: String) {
    // TODO lint that checks DeviceModel rust enum and ensures all variants are listed here
    // or even better, generate a kotlin sealed class from the rust enum
    when (model) {
        "SoundcoreA3968" -> Image(painterResource(R.drawable.sport_x20), null, modifier)
        "SoundcoreA3004" -> HeadphonesIcon(modifier)
        "SoundcoreA3027" -> HeadphonesIcon(modifier)
        "SoundcoreA3028" -> HeadphonesIcon(modifier)
        "SoundcoreA3029" -> HeadphonesIcon(modifier)
        "SoundcoreA3030" -> HeadphonesIcon(modifier)
        "SoundcoreA3031" -> HeadphonesIcon(modifier)
        "SoundcoreA3033" -> HeadphonesIcon(modifier)
        "SoundcoreA3035" -> HeadphonesIcon(modifier)
        "SoundcoreA3040" -> HeadphonesIcon(modifier)
        "SoundcoreA3116" -> SpeakerIcon(modifier)
        "SoundcoreA3926" -> EarbudsIcon(modifier)
        "SoundcoreA3930" -> EarbudsIcon(modifier)
        "SoundcoreA3931" -> EarbudsIcon(modifier)
        "SoundcoreA3933" -> EarbudsIcon(modifier)
        "SoundcoreA3935" -> EarbudsIcon(modifier)
        "SoundcoreA3936" -> EarbudsIcon(modifier)
        "SoundcoreA3939" -> EarbudsIcon(modifier)
        "SoundcoreA3945" -> EarbudsIcon(modifier)
        "SoundcoreA3947" -> EarbudsIcon(modifier)
        "SoundcoreA3948" -> EarbudsIcon(modifier)
        "SoundcoreA3949" -> EarbudsIcon(modifier)
        "SoundcoreA3951" -> EarbudsIcon(modifier)
        "SoundcoreA3955" -> EarbudsIcon(modifier)
        "SoundcoreA3959" -> EarbudsIcon(modifier)
        "SoundcoreDevelopment" -> HeadphonesIcon(modifier)
        else -> HeadphonesIcon(modifier)
    }
}

@Composable
private fun HeadphonesIcon(modifier: Modifier) {
    Icon(
        modifier = modifier,
        painter = painterResource(R.drawable.headphones_24px),
        contentDescription = stringResource(R.string.headphones),
    )
}

@Composable
private fun EarbudsIcon(modifier: Modifier) {
    Icon(
        modifier = modifier,
        painter = painterResource(R.drawable.earbuds_2_24px),
        contentDescription = stringResource(R.string.earbuds),
    )
}

@Composable
private fun SpeakerIcon(modifier: Modifier) {
    Icon(
        modifier = modifier,
        painter = painterResource(R.drawable.speaker_24px),
        contentDescription = stringResource(R.string.audio_speaker),
    )
}

@Preview(showBackground = true)
@Composable
private fun PreviewDeviceCard() {
    OpenSCQ30Theme {
        ConnectToDeviceCard(
            name = "Soundcore Life Q30",
            model = "SoundcoreA3028",
            macAddress = "AC:12:2F:C8:6E:08",
            isDemo = false,
        )
    }
}

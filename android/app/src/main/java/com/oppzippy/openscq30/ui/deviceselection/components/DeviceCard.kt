package com.oppzippy.openscq30.ui.deviceselection.components

import androidx.compose.foundation.Image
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.ui.LinkButton
import com.oppzippy.openscq30.ui.LocalBluetooth
import com.oppzippy.openscq30.ui.OutputLabel
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.linkColor
import com.oppzippy.openscq30.ui.mint
import com.oppzippy.openscq30.ui.paper
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.productImage
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.tr

@Composable
fun ConnectToDeviceCard(
    modifier: Modifier = Modifier,
    name: String,
    model: String,
    macAddress: String,
    isDemo: Boolean,
    connected: Boolean = false,
    callsOnly: Boolean = false,
    details: (() -> Unit)? = null,
) {
    val alias = pilotPreferences().getString("name-$macAddress", null)
    DeviceCardContainer(
        modifier,
        icon = { DeviceModelIcon(Modifier.size(50.dp), model) },
    ) {
        val title = alias ?: name
        val label = if (isDemo || androidx.compose.ui.platform.LocalInspectionMode.current) {
            name
        } else {
            com.oppzippy.openscq30.lib.bindings.translateDeviceModel(model)
        }
        Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!isDemo && !label.equals(title, true)) {
            Text(label, fontSize = 13.sp, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isDemo) {
            Text(stringResource(R.string.demo))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val message = LocalBluetooth.current.message(macAddress)
                Text(
                    message ?: when {
                        callsOnly -> tr("● Telefonie", "● Calls")
                        connected -> tr("● Verbunden", "● Connected")
                        else -> tr("Getrennt", "Disconnected")
                    },
                    modifier = Modifier.weight(1f),
                    color = if (message != null || connected) linkColor(macAddress) else dim,
                    fontSize = 12.sp,
                    maxLines = if (message == null) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (details != null) {
                    androidx.compose.material3.TextButton(onClick = details) {
                        Text(tr("Geräteinfo", "Device info"), fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            DeviceLinkRow(macAddress, connected, callsOnly)
        }
    }
}

@Composable
internal fun DeviceLinkRow(address: String, connected: Boolean, callsOnly: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("•• " + address.takeLast(5), Modifier.weight(1f), fontSize = 11.sp, color = dim, maxLines = 1)
        if (connected && !callsOnly) OutputLabel(address)
        LinkButton(address, connected)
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
        if (connected) Text(tr("●  Verbunden", "●  Connected"), color = com.oppzippy.openscq30.ui.mint)
        Text("•• " + macAddress.takeLast(5), fontSize = 11.sp, color = com.oppzippy.openscq30.ui.dim)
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
                    .fillMaxHeight(),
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
    val image = productImage(model)
    if (image != null) {
        Image(painterResource(image), null, Modifier.width(78.dp).height(54.dp))
    } else {
        Icon(
            modifier = modifier,
            painter = painterResource(R.drawable.headphones_24px),
            contentDescription = stringResource(R.string.headphones),
        )
    }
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

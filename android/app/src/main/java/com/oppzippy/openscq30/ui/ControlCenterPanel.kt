package com.oppzippy.openscq30.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.features.preferences.prefersDarkTheme
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme

@Composable
internal fun ControlCenterTheme(content: @Composable () -> Unit) {
    OpenSCQ30Theme {
        PilotColors(prefersDarkTheme(), pilotPreferences().accent(), content)
    }
}

@Composable
internal fun ControlCenterPanel(
    brand: String,
    title: String,
    device: String? = null,
    page: Any? = null,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(Modifier.widthIn(max = 414.dp).fillMaxWidth(), color = paper, shape = RoundedCornerShape(28.dp)) {
        Column(
            // The Multipoint frame already handles navigation. Never animate its measured height.
            (if (page == null) Modifier.animateContentSize(tween(160)) else Modifier).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                brand,
                Modifier.padding(start = 10.dp, top = 6.dp),
                color = mint,
                style = MaterialTheme.typography.labelLarge,
            )
            Column(Modifier.padding(horizontal = 10.dp).padding(bottom = 8.dp)) {
                Text(
                    title,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (!device.isNullOrBlank()) {
                    Text(
                        device,
                        color = dim,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            key(page) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) { content() }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                content = footer,
            )
        }
    }
}

@Composable
internal fun ControlCenterRow(
    name: String,
    icon: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    image: Int? = null,
    pinned: Boolean = false,
    muted: Boolean = false,
    status: String? = null,
    error: Boolean = false,
    enabled: Boolean = true,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val action = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(
            enabled = enabled,
            role = Role.Button,
            onClickLabel = actionLabel,
            onClick = onClick,
        )
    }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (highlighted) mint.copy(alpha = .12f) else Color.Transparent)
            .then(action).heightIn(min = 66.dp).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).alpha(if (muted) .5f else 1f), contentAlignment = Alignment.Center) {
            when {
                image != null -> ProductArt(image, Modifier.size(44.dp), thumbnail = true)
                icon == "phone" || icon == "tablet" -> LocalOutputArtwork(tablet = icon == "tablet")
                icon in deviceIcons -> SourceArtwork(icon)
                else -> Glyph(icon, if (highlighted) mint else dim, 28)
            }
            if (pinned) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(20.dp).background(paper, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Glyph("pin", mint, 15) }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                name,
                color = when {
                    highlighted -> mint
                    muted -> dim
                    else -> ink
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (status != null) {
                Text(
                    status,
                    color = if (error) MaterialTheme.colorScheme.error else dim,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { trailing() }
    }
}

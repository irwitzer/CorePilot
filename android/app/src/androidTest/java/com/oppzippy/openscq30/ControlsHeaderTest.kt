package com.oppzippy.openscq30

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.BluetoothActions
import com.oppzippy.openscq30.ui.Charge
import com.oppzippy.openscq30.ui.CodecDialog
import com.oppzippy.openscq30.ui.CodecReading
import com.oppzippy.openscq30.ui.ControlsLayout
import com.oppzippy.openscq30.ui.ControlsPreview
import com.oppzippy.openscq30.ui.ControlsScroll
import com.oppzippy.openscq30.ui.DeviceCarousel
import com.oppzippy.openscq30.ui.LocalBluetooth
import com.oppzippy.openscq30.ui.LocalControlsScroll
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.ProfileLabel
import com.oppzippy.openscq30.ui.rememberPreview
import com.oppzippy.openscq30.ui.swipeHost
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class ControlsHeaderTest : EmptyActivityTestBase() {
    @Test
    fun cardPowerHasIndependentProgressWithoutMedia() {
        var busy by mutableStateOf(false)
        var calls = 0
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                com.oppzippy.openscq30.ui.PowerButton(false, busy, false, "Power on") {
                    calls++
                    busy = true
                }
            }
        }
        val button = composeRule.onNodeWithTag("remote-power")
        val bounds = button.getUnclippedBoundsInRoot()
        button.performClick().assertIsNotEnabled()
        composeRule.onNodeWithTag("power-progress", useUnmergedTree = true).assertExists()
        assertEquals(bounds, button.getUnclippedBoundsInRoot())
        assertEquals(1, calls)
        composeRule.runOnIdle { busy = false }
        composeRule.onNodeWithTag("power-progress", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun actonUsesTheSameImageWithABluetoothAlias() {
        for (name in listOf("ACTON BLUETOOTH", "Acton", "AC TON")) {
            val entry = com.oppzippy.openscq30.ui.deviceselection.AudioEntry("id", name, "AC TON", null)
            assertEquals(R.drawable.marshall_acton, entry.artwork())
        }
    }

    @Test
    fun retryKeepsTheDevicePageAndItsButtonsInPlace() {
        val id = "11:22:33:44:55:66"
        var busy by mutableStateOf(false)
        var failed by mutableStateOf(false)
        val carousel = DeviceCarousel(listOf(id, "other"), id) {}
        val scroll = ControlsScroll()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(LocalControlsScroll provides scroll) {
                    com.oppzippy.openscq30.ui.LimitedControls(
                        com.oppzippy.openscq30.ui.deviceselection.AudioEntry(id, "X20", "X20 Neu", "SoundcoreA3968"),
                        carousel,
                        live = true,
                        retry = { busy = true },
                        released = true,
                        retrying = busy,
                        retryFailed = failed,
                    ) {}
                }
            }
        }
        val controls = composeRule.onNodeWithTag("control-link")
        val bluetooth = composeRule.onNodeWithTag("bluetooth-link")
        val title = composeRule.onNodeWithTag("device-title")
        val before = listOf(controls, bluetooth, title).map { it.getUnclippedBoundsInRoot() }
        controls.performClick()
        controls.assertIsNotEnabled()
        bluetooth.assertIsNotEnabled()
        composeRule.onNodeWithTag("control-progress", useUnmergedTree = true).assertExists()
        assertEquals(before, listOf(controls, bluetooth, title).map { it.getUnclippedBoundsInRoot() })
        composeRule.runOnIdle {
            failed = true
            busy = false
        }
        composeRule.onNodeWithTag("control-progress", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(before, listOf(controls, bluetooth, title).map { it.getUnclippedBoundsInRoot() })
        controls.performClick()
        controls.assertIsNotEnabled()
    }

    @Test
    fun cardKeepsControlsLeftOfBluetoothAndSkipsUnsupportedDevices() {
        val taps = mutableListOf<String>()
        var ready by mutableStateOf(false)
        var supported by mutableStateOf(true)
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(
                    LocalBluetooth provides BluetoothActions { _, disconnect, _ -> taps.add("bt-$disconnect") },
                    com.oppzippy.openscq30.ui.LocalCardControls provides { id ->
                        com.oppzippy.openscq30.ui.ControlLink(ready, true, false, false, false, {
                            taps.add("$id-$ready")
                            ready = !ready
                        })
                    },
                ) {
                    Box(Modifier.width(214.dp)) {
                        com.oppzippy.openscq30.ui.deviceselection.components.DeviceLinkRow(
                            "11:22",
                            true,
                            { taps.add("info") },
                            false,
                            supported,
                        )
                    }
                }
            }
        }
        val controls = composeRule.onNodeWithTag("control-link")
        val bluetooth = composeRule.onNodeWithTag("bluetooth-link")
        val bounds = bluetooth.getUnclippedBoundsInRoot()
        assertTrue(controls.getUnclippedBoundsInRoot().right <= bounds.left)
        controls.performClick()
        controls.performClick()
        bluetooth.performClick()
        composeRule.runOnIdle { supported = false }
        controls.assertDoesNotExist()
        assertEquals(bounds, bluetooth.getUnclippedBoundsInRoot())
        assertEquals(listOf("11:22-false", "11:22-true", "bt-true"), taps)
    }

    @Test
    fun controlsAndBluetoothHaveIndependentButtons() {
        val taps = mutableListOf<String>()
        var ready by mutableStateOf(true)
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(
                    LocalControlsScroll provides androidx.compose.runtime.remember { ControlsScroll() },
                    LocalBluetooth provides BluetoothActions { _, disconnect, _ -> taps.add("bt-$disconnect") },
                ) {
                    Box(Modifier.width(300.dp).height(460.dp)) {
                        ControlsLayout(
                            "AA", "Speaker", "Ready", null, null, {}, linked = true, modelReady = ready,
                            toggleControls = {
                                taps.add("controls-$ready")
                                ready = !ready
                            },
                        ) {}
                    }
                }
            }
        }
        val controls = composeRule.onNodeWithTag("control-link")
        val bluetooth = composeRule.onNodeWithTag("bluetooth-link")
        val bounds = bluetooth.getUnclippedBoundsInRoot()
        assertTrue(controls.getUnclippedBoundsInRoot().right <= bounds.left)
        controls.performClick()
        assertEquals(bounds, bluetooth.getUnclippedBoundsInRoot())
        controls.performClick()
        bluetooth.performClick()
        assertEquals(listOf("controls-true", "controls-false", "bt-true"), taps)
    }

    @Test
    fun cardUsesLinkUntilConnectedThenOnlyOpensControls() {
        val id = "11:22:33:44:55:66"
        val taps = mutableListOf<String>()
        var live by mutableStateOf(emptySet<String>())
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(
                    LocalBluetooth provides BluetoothActions { _, disconnect, open ->
                        taps.add("bt-$disconnect-$open")
                    },
                ) {
                    com.oppzippy.openscq30.ui.deviceselection.screens.DeviceListingScreen(
                        devices = listOf(
                            com.oppzippy.openscq30.lib.wrapper.PairedDevice(id, "SoundcoreA3968", false),
                        ),
                        live = live,
                        onDeviceClick = { taps.add("open") },
                    )
                }
            }
        }
        composeRule.onNodeWithText("55:66").performClick()
        composeRule.onNodeWithTag("bluetooth-link").performClick()
        composeRule.runOnIdle { live = setOf(id) }
        composeRule.onNodeWithText("55:66").performClick()
        composeRule.onNodeWithTag("bluetooth-link").performClick()
        assertEquals(listOf("bt-false-false", "bt-false-false", "open", "bt-true-false"), taps)
    }

    @Test
    fun compactDeviceCardKeepsOutputAndLinkSeparate() {
        val id = "11:22:33:44:55:66"
        var selected by mutableStateOf<String?>(id)
        var details = false
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(com.oppzippy.openscq30.ui.LocalOutput provides selected) {
                    Box(Modifier.width(288.dp)) {
                        com.oppzippy.openscq30.ui.deviceselection.components.ConnectToDeviceCard(
                            name = "Long headphones name for narrow screens",
                            model = "SoundcoreA3968",
                            macAddress = id,
                            isDemo = false,
                            connected = true,
                            details = { details = true },
                        )
                    }
                }
            }
        }
        val link = composeRule.onNodeWithTag("bluetooth-link").getUnclippedBoundsInRoot()
        val output = composeRule.onNodeWithTag("audio-output")
        assertTrue(output.getUnclippedBoundsInRoot().bottom <= link.top)
        val mac = composeRule.onNodeWithText("55:66").getUnclippedBoundsInRoot()
        assertTrue(mac.right <= link.left && mac.top >= link.top && mac.bottom <= link.bottom)
        composeRule.onNodeWithText("Device info").performClick()
        assertTrue(details)
        composeRule.runOnIdle { selected = null }
        output.assertDoesNotExist()
        assertEquals(link, composeRule.onNodeWithTag("bluetooth-link").getUnclippedBoundsInRoot())
    }

    @Test
    fun longTitleLeavesSpaceForDotsWithoutAddingHeight() {
        var count by mutableStateOf(1)
        var dark by mutableStateOf(true)
        val devices = listOf("A", "B", "C")
        composeRule.setContent {
            PilotColors(dark, Accent.Petrol) {
                Box(Modifier.safeDrawingPadding().width(320.dp).height(510.dp)) {
                    ControlsLayout(
                        "A",
                        "Sehr langer Gerätename mit zusätzlichen Zeichen · Long device name",
                        "Ready",
                        null,
                        DeviceCarousel(devices.take(count), "A") {},
                        {},
                        linked = false,
                    ) { Text("Item") }
                }
            }
        }
        val dots = composeRule.onNodeWithTag("device-dots")
        val header = composeRule.onNodeWithTag("controls-header")
        dots.assertDoesNotExist()
        val height = header.getUnclippedBoundsInRoot().let { it.bottom - it.top }
        for (size in 2..3) {
            composeRule.runOnIdle {
                count = size
                dark = size == 2
            }
            val title = composeRule.onNodeWithTag("device-title").getUnclippedBoundsInRoot()
            val marks = dots.getUnclippedBoundsInRoot()
            assertTrue(title.right <= marks.left && marks.top >= title.top && marks.bottom <= title.bottom)
            assertEquals(height, header.getUnclippedBoundsInRoot().let { it.bottom - it.top })
        }
    }

    @Test
    fun compactHeaderCyclesFromTheLinkButtonAndRestoresEachList() {
        val scroll = ControlsScroll()
        val taps = mutableListOf<String>()
        val devices = listOf("Speaker", "Earbuds")
        var device by mutableStateOf(devices.first())
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(
                    LocalControlsScroll provides scroll,
                    LocalBluetooth provides BluetoothActions { address, _, _ -> taps.add(address) },
                ) {
                    Box(Modifier.safeDrawingPadding().width(320.dp).height(510.dp).swipeHost(scroll)) {
                        key(device) {
                            ControlsLayout(
                                address = device,
                                title = device,
                                status = "Disconnected",
                                picture = null,
                                carousel = DeviceCarousel(devices, device) { device = it },
                                info = { taps.add("info") },
                                linked = false,
                            ) {
                                repeat(18) { Text("Item $it", Modifier.height(60.dp)) }
                            }
                        }
                    }
                }
            }
        }
        val header = composeRule.onNodeWithTag("controls-header")
        val expanded = header.getUnclippedBoundsInRoot().let { it.bottom - it.top }
        val cards = composeRule.onNodeWithTag("controls-cards")
        cards.performTouchInput { swipeUp(durationMillis = 550) }
        val collapsed = header.getUnclippedBoundsInRoot().let { it.bottom - it.top }
        assertTrue(collapsed < expanded)
        cards.performTouchInput { swipeUp(durationMillis = 550) }
        val first = composeRule.onNodeWithText("Item 0")
        val original = first.getUnclippedBoundsInRoot().top
        val link = composeRule.onNodeWithTag("bluetooth-link")
        link.performTouchInput { swipe(center, center + Offset(width * 2f, 0f), 400) }
        composeRule.onNodeWithText("Earbuds").assertExists()
        assertTrue(taps.isEmpty())
        assertEquals(collapsed, header.getUnclippedBoundsInRoot().let { it.bottom - it.top })
        assertTrue(first.getUnclippedBoundsInRoot().top > original)
        header.performTouchInput { swipe(center, Offset(1f, center.y), 400) }
        composeRule.onNodeWithText("Speaker").assertExists()
        assertEquals(original, first.getUnclippedBoundsInRoot().top)
        header.performTouchInput { swipeDown(durationMillis = 600) }
        assertTrue(header.getUnclippedBoundsInRoot().let { it.bottom - it.top } > collapsed)
        link.performClick()
        assertEquals(listOf("Speaker"), taps)
    }

    @Test
    fun draggingCardsReturnsToFirstItemBeforeExpandingThePicture() {
        val scroll = ControlsScroll()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(LocalControlsScroll provides scroll) {
                    Box(Modifier.safeDrawingPadding().width(320.dp).height(510.dp).swipeHost(scroll)) {
                        ControlsLayout("A", "A", "Ready", null, null, {}, linked = false) {
                            repeat(9) { Text("Item $it", Modifier.height(60.dp)) }
                        }
                    }
                }
            }
        }
        val header = composeRule.onNodeWithTag("controls-header")
        val cards = composeRule.onNodeWithTag("controls-cards")
        val first = composeRule.onNodeWithText("Item 0")
        fun headerBottom() = header.getUnclippedBoundsInRoot().bottom
        fun firstOffset() = first.getUnclippedBoundsInRoot().top - headerBottom()

        val top = firstOffset()
        repeat(2) { cards.performTouchInput { swipeUp(durationMillis = 600) } }
        val collapsed = headerBottom()
        val scrolled = firstOffset()
        assertTrue(scrolled < top)
        cards.performTouchInput {
            swipe(Offset(center.x, height * .15f), Offset(center.x, height * .4f), 700)
        }
        assertEquals(collapsed, headerBottom())
        assertTrue(firstOffset() > scrolled)
        assertTrue(firstOffset() < top)

        // The remainder of this same drag must reveal the picture.
        cards.performTouchInput { swipeDown(durationMillis = 700) }
        assertTrue(headerBottom() > collapsed)
        assertTrue(kotlin.math.abs((firstOffset() - top).value) < 1f)
    }

    @Test
    fun replacingThePreviewDuringASwipePreservesTheGestureAndIgnoresCardDrags() {
        val scroll = ControlsScroll()
        val steps = mutableListOf<String>()
        var opening by mutableStateOf(true)
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(LocalControlsScroll provides scroll) {
                    Box(Modifier.safeDrawingPadding().width(320.dp).height(510.dp).swipeHost(scroll)) {
                        key(opening) {
                            ControlsLayout(
                                address = "A",
                                title = "A",
                                status = if (opening) "Opening" else "Ready",
                                picture = null,
                                carousel = DeviceCarousel(listOf("A", "B", "C"), "A") { steps.add(it) },
                                info = {},
                                linked = false,
                                opening = opening,
                            ) {
                                Text("Content")
                            }
                        }
                    }
                }
            }
        }
        val header = composeRule.onNodeWithTag("controls-header")
        header.performTouchInput {
            down(center)
            moveTo(Offset(width * .36f, center.y))
        }
        composeRule.runOnIdle { opening = false }
        composeRule.onNodeWithText("Ready").assertExists()
        header.performTouchInput {
            moveTo(Offset(1f, center.y))
            up()
        }
        composeRule.onNodeWithTag("controls-cards").performTouchInput {
            swipe(center, Offset(width - 1f, center.y), 300)
        }
        composeRule.runOnIdle { assertEquals(listOf("B"), steps) }
    }

    @Test
    fun identicalProductsShareArtworkButNeverShareReadingsAfterDisconnection() {
        var devices by mutableStateOf(listOf("left", "right"))
        lateinit var preview: ControlsPreview
        composeRule.setContent {
            preview = rememberPreview(devices, devices.map { R.drawable.generic_earbuds })
        }
        composeRule.waitUntil(5000) { preview.photos.isNotEmpty() }
        composeRule.runOnIdle {
            assertEquals(1, preview.photos.size)
            for ((index, id) in devices.withIndex()) {
                preview.titles[id] = "Pair $index"
                preview.readings[id] = listOf(Charge("L", 70 + index, ""))
            }
            devices = listOf("right")
        }
        composeRule.runOnIdle {
            assertEquals(mapOf("right" to "Pair 1"), preview.titles)
            assertEquals(setOf("right"), preview.readings.keys)
            assertEquals(71, preview.readings.getValue("right").single().percent)
            devices = emptyList()
        }
        composeRule.runOnIdle {
            assertTrue(preview.photos.isEmpty())
            assertTrue(preview.readings.isEmpty())
            assertTrue(preview.titles.isEmpty())
        }
    }

    @Test
    fun codecButtonsStayPutAndWaitForReadback() {
        var active by mutableStateOf(1)
        var pending by mutableStateOf<Int?>(null)
        val requests = mutableListOf<Int>()
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                CodecDialog(
                    CodecReading(active, setOf(0, 1)),
                    listOf(ProfileLabel("A2DP", true), ProfileLabel("AVRCP", false)),
                    true,
                    pending,
                    null,
                    {
                        requests.add(it)
                        pending = it
                    },
                    {},
                )
            }
        }
        val aac = composeRule.onNodeWithText("AAC")
        val sbc = composeRule.onNodeWithText("SBC")
        composeRule.onNodeWithText("A2DP | AVRCP").assertExists()
        val before = aac.getUnclippedBoundsInRoot().left
        sbc.performClick()
        aac.assertIsSelected()
        sbc.assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(listOf(0), requests)
            active = 0
            pending = null
        }
        sbc.assertIsSelected()
        assertEquals(before, aac.getUnclippedBoundsInRoot().left)
    }
}

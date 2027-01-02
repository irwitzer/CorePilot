package com.oppzippy.openscq30

import android.app.NotificationManager
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.oppzippy.openscq30.actions.addAndConnectToDemoDevice
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.features.soundcoredevice.service.NOISE
import com.oppzippy.openscq30.features.soundcoredevice.service.NOISE_ID
import com.oppzippy.openscq30.features.soundcoredevice.service.PEERS
import com.oppzippy.openscq30.features.soundcoredevice.service.PEER_ID
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.newSessionWithInMemoryDb
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.hilt.OpenSCQ30SessionModule
import com.oppzippy.openscq30.ui.noise
import com.oppzippy.openscq30.ui.noiseChoices
import com.oppzippy.openscq30.ui.noiseLabel
import com.oppzippy.openscq30.ui.sources
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@UninstallModules(OpenSCQ30SessionModule::class)
@HiltAndroidTest
class NotificationTest : OpenSCQ30RootTestBase() {
    @BindValue val session: OpenScq30Session = runBlocking { newSessionWithInMemoryDb() }

    @get:Rule(order = 0)
    val notificationPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("pilot", 0)
    private val system get() = context.getSystemService(NotificationManager::class.java)
    private val keys = listOf("permanent", PEERS, NOISE)
    private lateinit var original: Map<String, Boolean?>
    private val ui get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Before fun enable() {
        original = keys.associateWith { prefs.all[it] as? Boolean }
        prefs.edit().apply { keys.forEach { putBoolean(it, true) } }.apply()
    }

    @After fun restore() {
        prefs.edit().apply {
            original.forEach { (key, value) -> if (value == null) remove(key) else putBoolean(key, value) }
        }.apply()
    }

    private fun note(id: Int) = system.activeNotifications.firstOrNull { it.id == id && it.tag == null }?.notification

    // Inflate the actual RemoteViews and exercise their PendingIntents, including slot visibility.
    private fun controls(id: Int): List<android.view.View> {
        val notification = note(id) ?: return emptyList()
        val content = notification.bigContentView ?: return emptyList()
        val view = content.apply(context, android.widget.FrameLayout(context))
        return com.oppzippy.openscq30.features.soundcoredevice.service.slotIds
            .map { view.findViewById<android.view.View>(it) }
            .filter { it.visibility == android.view.View.VISIBLE }
    }

    private fun connect(model: String = "SoundcoreA3968") {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel(model), openCategories = false)
        composeRule.waitUntil(8000) { DeviceService.current.value != null }
        composeRule.waitUntil(8000) { note(DeviceService.NOTIFICATION_ID) != null }
    }

    @Test fun minimalOpensAppWithoutDisconnectAction() {
        connect("SoundcoreA3028")
        val n = requireNotNull(note(DeviceService.NOTIFICATION_ID))
        assertTrue(n.actions.isNullOrEmpty())
        assertNull(note(PEER_ID))
        ui.pressHome()
        n.contentIntent.send()
        assertTrue(ui.wait(Until.hasObject(By.pkg(context.packageName)), 5000))
    }

    @Test fun stopsAndRemovesAllThreeNotifications() {
        connect()
        composeRule.waitUntil(8000) { note(PEER_ID) != null && note(NOISE_ID) != null }
        val notes = listOf(DeviceService.NOTIFICATION_ID, PEER_ID, NOISE_ID)
        composeRule.waitUntil(8000) {
            system.activeNotifications.filter { it.tag == null && it.id in notes }
                .map { it.notification.channelId }.distinct().size == 3
        }
        context.sendBroadcast(Intent(DeviceService.ACTION_DISCONNECT).setPackage(context.packageName))
        composeRule.waitUntil(8000) { notes.all { note(it) == null } }
    }

    @Test fun controlsKeepTheCheckOutOfTheLabelAndPreserveIconPositions() {
        connect()
        composeRule.waitUntil(8000) { note(NOISE_ID) != null && note(PEER_ID) != null }
        val manager = requireNotNull(DeviceService.current.value)
        val state = requireNotNull(manager.sources(prefs))
        val slots = state.order.filterNot { it == state.active.first() }.take(3)
        val status = com.oppzippy.openscq30.features.soundcoredevice.service.multipointStatus(
            slots,
            state.active,
            state.names,
        )
        for ((id, category) in listOf(NOISE_ID to "ANC", PEER_ID to "Multipoint")) {
            val n = requireNotNull(note(id))
            val suffix = if (id == NOISE_ID) noiseLabel(requireNotNull(manager.noise())) else status
            assertTrue(n.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString().endsWith(" • $suffix"))
            for (layout in listOf(n.contentView, n.bigContentView)) {
                val view = requireNotNull(layout).apply(context, android.widget.FrameLayout(context))
                val categoryView = view.findViewById<android.widget.TextView>(R.id.quick_category)
                assertEquals(" • $category", categoryView.text.toString())
                val icons = listOf(R.id.quick_icon_1, R.id.quick_icon_2, R.id.quick_icon_3)
                val labels = listOf(R.id.quick_text_1, R.id.quick_text_2, R.id.quick_text_3)
                val images = icons.map { view.findViewById<android.widget.ImageView>(it).drawable }
                assertEquals(1, images.map { it.intrinsicWidth to it.intrinsicHeight }.distinct().size)
                for (label in labels) {
                    assertTrue('✓' !in view.findViewById<android.widget.TextView>(label).text)
                }
                if (id == NOISE_ID) {
                    val first = view.findViewById<android.widget.TextView>(R.id.quick_text_1).text
                    assertEquals(
                        if (layout ===
                            n.contentView
                        ) {
                            "Trans."
                        } else {
                            noiseLabel("Transparency")
                        },
                        first.toString(),
                    )
                }
            }
        }
    }

    @Test fun modesAreIndependentAndOrdered() {
        connect()
        composeRule.waitUntil(8000) { note(NOISE_ID) != null && note(PEER_ID) != null }
        val actions = controls(NOISE_ID)
        assertEquals(
            noiseChoices.map(::noiseLabel),
            actions.map {
                it.contentDescription.toString().substringBefore(" ·")
            },
        )
        assertTrue(actions.last().performClick())
        composeRule.waitUntil(6000) { DeviceService.current.value?.noise() == "Normal" }
        prefs.edit().putBoolean(NOISE, false).apply()
        composeRule.waitUntil(6000) { note(NOISE_ID) == null }
        assertNotNull(note(PEER_ID))
    }

    @Test fun hidingEveryRemoteSourceRemovesOnlyTheSourceActions() {
        connect()
        composeRule.waitUntil(8000) { controls(PEER_ID).size == 3 }
        val manager = requireNotNull(DeviceService.current.value)
        val state = requireNotNull(manager.sources(prefs))
        val hiddenKey = com.oppzippy.openscq30.ui.SourceBook(prefs, manager.demo).hiddenKey
        val previous = prefs.getStringSet(hiddenKey, null)?.toSet()
        try {
            for (count in 2 downTo 0) {
                val hidden = state.order.filterNot { it == state.active.first() }.drop(count).toSet()
                prefs.edit().putStringSet(hiddenKey, hidden).apply()
                composeRule.waitUntil(6000) { controls(PEER_ID).size == count }
                assertEquals(
                    state.order.filterNot { it == state.active.first() }.take(count).map(state.names::get),
                    controls(PEER_ID).map { it.contentDescription.toString().substringBefore(" · ") },
                )
            }
            assertNull(note(PEER_ID))
            assertNotNull(note(NOISE_ID))
            assertNotNull(note(DeviceService.NOTIFICATION_ID))
        } finally {
            prefs.edit().putStringSet(hiddenKey, previous).apply()
        }
    }

    @Test fun connectedRemoteStaysInItsSlotAfterSwitch() {
        connect()
        composeRule.waitUntil(8000) { controls(PEER_ID).isNotEmpty() }
        val manager = requireNotNull(DeviceService.current.value)
        val state = requireNotNull(manager.sources(prefs))
        val slots = state.order.filterNot { it == state.active.first() }.take(3)
        val labels = slots.map(state.names::get)
        fun displayed() = controls(PEER_ID).map { it.contentDescription.toString().substringBefore(" · ") }
        assertEquals(labels, displayed())
        val i = slots.indexOfFirst { it in state.targets }
        val target = slots[i]
        assertTrue(controls(PEER_ID)[i].performClick())
        composeRule.waitUntil(9000) { manager.sources(prefs)?.active?.contains(target) == true }
        composeRule.waitUntil(6000) {
            controls(PEER_ID).getOrNull(i)?.contentDescription.toString().contains(" · ")
        }
        assertEquals(labels, displayed())
        assertTrue(state.keep in requireNotNull(manager.sources(prefs)).active)
    }
}

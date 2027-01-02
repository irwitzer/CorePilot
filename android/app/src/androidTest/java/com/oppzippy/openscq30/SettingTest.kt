package com.oppzippy.openscq30

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.oppzippy.openscq30.actions.addAndConnectToDemoDevice
import com.oppzippy.openscq30.extensions.assertRangeValueApproxEquals
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.newSessionWithInMemoryDb
import com.oppzippy.openscq30.lib.bindings.translateCategoryId
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.bindings.translateSettingId
import com.oppzippy.openscq30.lib.hilt.OpenSCQ30SessionModule
import com.oppzippy.openscq30.ui.asPreset
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Test

@UninstallModules(OpenSCQ30SessionModule::class)
@HiltAndroidTest
class SettingTest : OpenSCQ30RootTestBase() {
    // Room and the native preset store have independent lifetimes.
    @BindValue
    val session: OpenScq30Session = runBlocking { newSessionWithInMemoryDb() }

    @Test
    fun selectPresetRoundTrip() = verifyPreset(
        "SoundcoreA31B1",
        mapOf("voicePrompt" to com.oppzippy.openscq30.lib.wrapper.Value.BoolValue(false)),
    )

    @Test
    fun sportPresetRoundTrip() = verifyPreset(
        "SoundcoreA3968",
        mapOf(
            "ambientSoundMode" to com.oppzippy.openscq30.lib.wrapper.Value.StringValue("NoiseCanceling"),
            "windNoiseSuppression" to com.oppzippy.openscq30.lib.wrapper.Value.BoolValue(false),
        ),
    )

    @Test
    fun volumeLimitingIsNotExposed() = verifyVolumeExclusion("SoundcoreA3035")

    @Test
    fun volumeBalanceIsNotExposed() = verifyVolumeExclusion("SoundcoreA3876")

    private fun verifyVolumeExclusion(model: String) {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel(model), openCategories = false)
        composeRule.waitUntil(8000) {
            com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.current.value != null
        }
        val device = requireNotNull(
            com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.current.value,
        ).device
        val excluded = setOf(
            "volume",
            "volumeBalance",
            "limitHighVolume",
            "limitHighVolumeDbLimit",
            "limitHighVolumeRefreshRate",
        )
        check("limitHighVolume" !in device.categories())
        val visible = device.categories().flatMap { device.settingsInCategory(it) }
        check("volumeAdjustments" in visible)
        check(visible.none { it in excluded })
        check(device.readSettings(null).none { it.id in excluded })
        check(excluded.all { device.setting(it) == null })
    }

    private fun verifyPreset(model: String, values: Map<String, com.oppzippy.openscq30.lib.wrapper.Value>) {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel(model), openCategories = false)
        composeRule.waitUntil(8000) {
            com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.current.value != null
        }
        val device = requireNotNull(
            com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.current.value,
        ).device
        fun snapshot() = device.readSettings(null).associate { it.id to it.value.toValue() }
        val before = snapshot()
        check("volume" !in before)
        val preset = values.asPreset("Night")
        session.quickPresetHandler().use { store ->
            runBlocking {
                check(store.saveSelection(device, preset))
                check(store.quickPresets(device).single() == preset)
                check(snapshot() == before)
                store.activate(device, preset.name)
                check(snapshot().filterKeys { it in values } == values)
                check(snapshot().filterKeys { it !in values } == before.filterKeys { it !in values })
                check(
                    !store.saveSelection(
                        device,
                        mapOf(
                            "volume" to
                                com.oppzippy.openscq30.lib.wrapper.Value.I32Value(4),
                        ).asPreset("invalid"),
                    ),
                )
                check(store.saveSelection(device, values.toList().takeLast(1).toMap().asPreset("Night")))
                check(store.quickPresets(device).single().fields.size == 1)
            }
        }
    }

    @Test
    fun backupRoundTrip() = runBlocking {
        val app = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val recoveryDir = java.io.File(app.cacheDir, "restore-test-${System.nanoTime()}")
        check(recoveryDir.mkdir())
        val ctx = object : android.content.ContextWrapper(
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext,
        ) {
            override fun getNoBackupFilesDir() = recoveryDir
            override fun getSharedPreferences(name: String, mode: Int) =
                baseContext.getSharedPreferences("${recoveryDir.name}-$name", mode)
        }
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            ctx,
            com.oppzippy.openscq30.room.AppDatabase::class.java,
        ).build()
        val archive = com.oppzippy.openscq30.ui.settings.SettingsArchive(
            ctx,
            dagger.Lazy {
                session
            },
            dagger.Lazy { db },
        )
        val file = java.io.File.createTempFile("test", ".corepilot", ctx.cacheDir)
        val uri = android.net.Uri.fromFile(file)
        val prefs = ctx.getSharedPreferences("pilot", 0)
        try {
            prefs.edit().clear().putString("name-a", "Küche").putStringSet("hidden-a", setOf("b"))
                .putString("cards-a", "PROMPT,TIMER").putStringSet("hidden-cards-a", setOf("TIMER"))
                .putBoolean("lab", true).commit()
            archive.save(uri)
            check(org.json.JSONObject(file.readText()).getString("format") == "OwlSwitch")
            val current = archive.preview(uri)
            file.writeText(file.readText().replace("OwlSwitch", "CorePilot"))
            check(archive.preview(uri) == current)
            prefs.edit().clear().commit()
            val payload = archive.preview(uri)
            check(!prefs.contains("name-a"))
            archive.restore(payload)
            check(archive.hasPoint)
            check(!org.json.JSONObject(archive.recovery()).getJSONObject("pilot").has("name-a"))
            check(prefs.getString("cards-a", null) == "PROMPT,TIMER")
            check(prefs.getStringSet("hidden-cards-a", null) == setOf("TIMER"))
            check(prefs.getBoolean("lab", false))
            check(prefs.getString("name-a", null) == "Küche" && prefs.getStringSet("hidden-a", null) == setOf("b"))
            file.writeText(file.readText().replace("Küche", "Test"))
            check(runCatching { archive.preview(uri) }.isFailure)
            check(prefs.getString("name-a", null) == "Küche")
            val before = archive.recovery()
            archive.restore(before)
            check(!prefs.contains("name-a"))
            archive.restore(archive.recovery())
            check(prefs.getString("name-a", null) == "Küche")
            val invalid = org.json.JSONObject(payload)
            invalid.getJSONObject("pilot").put("language", "bad")
            check(runCatching { archive.restore(invalid.toString()) }.isFailure)
            check(prefs.getString("name-a", null) == "Küche")
            check(!prefs.contains("language"))
        } finally {
            db.close()
            file.delete()
            listOf("pilot", "preferences", "corepilot-backup", "owlswitch-drive").forEach {
                app.deleteSharedPreferences("${recoveryDir.name}-$it")
            }
            recoveryDir.listFiles()?.forEach { it.delete() }
            recoveryDir.delete()
        }
    }

    @Test
    fun aboutShowsInlineCreditsAndReturnsToLicenses() {
        awaitText("Start demo")
        composeRule.onNodeWithText("More").performClick()
        composeRule.onNodeWithText("About OwlSwitch").performScrollTo().performClick()
        val version = "OwlSwitch " + BuildConfig.VERSION_NAME + " · Beta"
        awaitText(version)
        val overview = composeRule.onNodeWithTag("about-list")
        for (text in listOf("Report an OwlSwitch bug", "OpenSCQ30 on GitHub", "Sponsor Kyle on GitHub")) {
            overview.performScrollToNode(hasText(text))
            composeRule.onNodeWithText(text).assertExists()
        }
        overview.performScrollToNode(hasText("Third-party notices"))
        for ((entry, heading) in listOf(
            "GNU GPL v3 · Full text" to "GNU GPL v3",
            "Components and licenses" to "Components",
            "Third-party notices" to "License texts",
        )) {
            composeRule.onNodeWithText(entry).performClick()
            awaitText(heading)
            composeRule.onNodeWithText("Back").performClick()
            awaitText("Third-party notices")
        }
        overview.performScrollToNode(hasText(version))
    }

    @Test
    fun bundledLicensesCoverTheListedComponents() {
        val assets = composeRule.activity.assets
        fun lines(file: String) = assets.open("legal/$file.txt").bufferedReader().use { it.readLines() }
        val components = lines("components").filter { " · " in it }.map { it.substringBefore(" · ") }
        check(components.isNotEmpty())
        val notices = lines("notices").toSet()
        check(notices.containsAll(components)) { "Missing notices for ${components - notices}" }
        check(lines("gpl-3.0").any { "END OF TERMS AND CONDITIONS" in it })
    }

    @Test
    fun disconnectedActions() {
        awaitText("OwlSwitch " + BuildConfig.VERSION_NAME)
        composeRule.onNodeWithText("Start demo").assertExists()
        composeRule.onNodeWithText("Add device").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasText("Choose model manually")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Choose model manually").performClick()
        composeRule.waitUntil(5000) { composeRule.onAllNodesWithTag("modelList").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun dashboardAndBothEars() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3968"), openCategories = false)
        awaitText("Button controls")
        composeRule.onNodeWithText("Equalizer").assertDoesNotExist()
        composeRule.onNodeWithText("Button controls").performScrollTo().performClick()
        awaitText("Both")
        composeRule.onNodeWithText("Both").performClick()
        composeRule.onNodeWithText("Single press").performClick()
        composeRule.onNodeWithText("Play Pause").performClick()
        awaitText("Play Pause")
        composeRule.onNodeWithText("Left").performClick()
        awaitText("Play Pause")
        composeRule.onNodeWithText("Right").performClick()
        awaitText("Play Pause")
        composeRule.onNodeWithText("Cycle through modes").assertExists()
    }

    @Test
    fun soundOnSportOffersNoiseThenPresetsThenEqualizer() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3968"), openCategories = false)
        awaitText("Multipoint")
        composeRule.onNodeWithTag("tab-Sound").performClick()
        awaitText("Noise control")
        val top = composeRule.onNodeWithTag("sound-device").fetchSemanticsNode().positionInRoot.y
        val noise = composeRule.onNodeWithText("Noise control").fetchSemanticsNode().positionInRoot.y
        val profiles = composeRule.onNodeWithTag("sound-profiles").fetchSemanticsNode().positionInRoot.y
        val eq = composeRule.onNodeWithTag("sound-equalizer").fetchSemanticsNode().positionInRoot.y
        org.junit.Assert.assertTrue(top < noise && noise < profiles && profiles < eq)
        composeRule.onNodeWithText("Equalizer").performScrollTo().assertExists()
        composeRule.onNodeWithText("Save curve").performScrollTo().assertExists()
    }

    @Test
    fun soundOnSelectOffersSpeakerPresetsAndNineEditableBandsWithoutNoise() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA31B1"), openCategories = false)
        composeRule.onNodeWithTag("tab-Sound").performClick()
        awaitText("Bass Boost")
        composeRule.onNodeWithText("Noise control").assertDoesNotExist()
        composeRule.onNodeWithText("Bass Boost").performScrollTo().performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasText("Bass Boost") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Save curve").performScrollTo()
        for (hz in listOf(80, 150, 300, 600, 1200, 2500, 5000, 9800, 20000)) {
            composeRule.onNodeWithTag("band-$hz").assertExists()
        }
    }

    @Test
    fun remembersRightEdgeAfterChangingTabs() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3968"), openCategories = false)
        awaitText("Multipoint")
        val strip = composeRule.onNodeWithTag("peer-strip")
        fun atEnd(): Boolean {
            val semantics = strip.fetchSemanticsNode().config
            val axis = semantics[androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange]
            return axis.value() == axis.maxValue()
        }
        strip.performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.waitUntil(5000) { atEnd() }
        composeRule.onNodeWithTag("tab-Devices").performClick()
        composeRule.onNodeWithTag("tab-Home").performClick()
        awaitText("Multipoint")
        composeRule.waitUntil(5000) { atEnd() }
        strip.performTouchInput { swipeRight() }
        composeRule.waitForIdle()
    }

    @Test
    fun longPressOpensEditingWithoutSwitch() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3968"), openCategories = false)
        awaitText("Multipoint")
        composeRule.onNodeWithTag("source-1").performTouchInput {
            longClick(center, 750)
        }
        awaitText("Done")
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithTag("source-1").assertIsSelected()
        composeRule.onNodeWithText("Multipoint").performClick()
        composeRule.onNodeWithContentDescription("Unpin Phone").performClick()
        composeRule.onNodeWithContentDescription("Pin Phone").performClick()
        composeRule.onNodeWithContentDescription("Hide Laptop").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Show Laptop").performClick()
    }

    @Test
    fun dragSecondConnection() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3968"), openCategories = false)
        fun connected(i: Int) =
            composeRule.onAllNodes(hasTestTag("source-$i") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        composeRule.waitUntil(8000) { connected(1) }
        val laptop = composeRule.onNodeWithTag("source-1")
        val tablet = composeRule.onNodeWithTag("source-2")
        val delta = tablet.fetchSemanticsNode().boundsInRoot.center - laptop.fetchSemanticsNode().boundsInRoot.center
        laptop.performTouchInput { swipe(center, center + delta, 400) }
        composeRule.waitUntil(8000) { connected(0) && connected(2) && !connected(1) }
        composeRule.onNodeWithText("Connection confirmed").assertDoesNotExist()
        laptop.performClick()
        composeRule.waitUntil(8000) { connected(0) && connected(1) && !connected(2) }
    }

    private fun openCategory(id: String) {
        val label = translateCategoryId(id)
        awaitText(label)
        composeRule.onNodeWithText(label).performClick()
    }

    @Test
    fun switchSecondSportX20Peer() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3968"), openCategories = false)
        awaitText("Multipoint")
        composeRule.onNodeWithText("Multipoint").performClick()
        composeRule.onNodeWithText("Reorder").performClick()
        composeRule.onNodeWithContentDescription("Move Laptop down").performClick()
        composeRule.onNodeWithContentDescription("Move Laptop up").performClick()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithContentDescription("Disconnect Laptop").performScrollTo().performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasContentDescription("Connect Laptop"),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Connect Tablet").performScrollTo().performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasTestTag("source-2") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("source-0").assertIsSelected()
    }

    @Test
    fun testWindNoiseSuppression() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3959"))
        openCategory("soundModes")
        composeRule.onNodeWithText(translateSettingId("windNoiseSuppression"))
            .assertIsOff()
            .performClick()
            .assertIsOn()
    }

    @Test
    fun testCustomNoiseCanceling() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))
        openCategory("soundModes")
        composeRule.onNodeWithTag(translateSettingId("customNoiseCanceling") + " slider")
            .assertRangeValueApproxEquals(0f)
            // Material expands the accessibility bounds beyond the visible
            // track. Tap the final detent inside the card, not the outer margin.
            .performTouchInput { click(centerRight.copy(x = width * .97f)) }
            .assertRangeValueApproxEquals(10f)
    }

    @Test
    fun testNoiseCancelingMode() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))
        openCategory("soundModes")
        composeRule.onNodeWithText("Noise Canceling").performClick()
        composeRule.onNodeWithText("Normal").performClick().assertExists()
        composeRule.onNodeWithText("Noise Canceling").assertDoesNotExist()
    }

    @Test
    fun testPresetEqualizerProfile() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))
        openCategory("equalizer")
        composeRule.onNodeWithText("Neutral").assertExists()
        composeRule.onNodeWithText("Soundcore Signature").assertDoesNotExist()
        composeRule.onNodeWithText("Acoustic").performClick()
        // TODO assert that Acoustic is selected
    }

    @Test
    fun testCustomEqualizerProfile() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))
        openCategory("equalizer")
        composeRule.onNodeWithText(getString(R.string.custom)).performClick()

        // Add a custom equalizer profile
        composeRule.onNodeWithContentDescription(getString(R.string.add)).performClick()
        composeRule.onNodeWithText(getString(R.string.name)).performTextInput("Test Profile 2")
        composeRule.onNodeWithText(getString(R.string.create)).performClick()

        // Select it
        composeRule.onNodeWithText(getString(R.string.none)).performClick()
        composeRule.onNodeWithText("Test Profile 2").performClick().assertExists()

        // Delete it
        composeRule.onNodeWithContentDescription(getString(R.string.delete)).performClick()
        composeRule.onNodeWithText(getString(R.string.delete)).performClick()
        composeRule.onNodeWithText("Test Profile 2").assertDoesNotExist()
    }

    @Test
    fun testExportEqualizerProfile() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))

        // Add a custom equalizer profile
        // TODO add multiple profiles
        openCategory("equalizer")
        composeRule.onNodeWithText(getString(R.string.custom)).performClick()
        composeRule.onNodeWithContentDescription(getString(R.string.add)).performClick()
        composeRule.onNodeWithText(getString(R.string.name)).performTextInput("Test Profile")
        composeRule.onNodeWithText(getString(R.string.create)).performClick()
        composeRule.onNodeWithContentDescription(getString(R.string.back)).performClick()

        // Select it for export
        openCategory("equalizerImportExport")
        composeRule.onNode(hasTextExactly("Test Profile") and isToggleable()).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasTextExactly("Test Profile") and isToggleable()).assertIsOn()
    }

    @Test
    fun testEqualizer() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))
        openCategory("equalizer")
        composeRule.onNodeWithText(getString(R.string.custom)).performClick()
        val firstBandTextInput = hasTestTag("equalizerInput100")
        composeRule.onNode(firstBandTextInput).performTextClearance()
        composeRule.onNode(firstBandTextInput).performTextInput("2")
        composeRule.onNode(firstBandTextInput).assertTextContains("2.0")
        composeRule.onAllNodesWithTag("equalizerSlider").onFirst().performTouchInput { swipeLeft(centerY, left) }
        composeRule.onNode(firstBandTextInput).assertTextContains("-12.0")
    }

    @Test
    fun testImportString() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3951"))
        openCategory("equalizerImportExport")
        composeRule.onNodeWithText(translateSettingId("importCustomEqualizerProfiles")).performTextInput(
            """[{"name": "test profile", "volumeAdjustments": [0.0, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7]}]""",
        )
        composeRule.onNodeWithContentDescription(getString(R.string.import_)).performClick()
        composeRule.onNodeWithText(getString(R.string.confirm)).performClick()
        composeRule.onNodeWithText("test profile").assertExists()
    }

    @Test
    fun testA3116PresetEqualizerProfile() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3116"))
        openCategory("equalizer")
        composeRule.onNodeWithText("Bass Up").performClick()
        composeRule.onNode(hasTextExactly(getString(R.string.none)) and hasAnyAncestor(isDialog()))
            .performClick()
        composeRule.onNodeWithText("Bass Up").assertDoesNotExist()
    }

    @Test
    fun testA3116CustomEqualizerProfile() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3116"))
        openCategory("equalizer")

        // Add a custom equalizer profile
        composeRule.onNodeWithContentDescription(getString(R.string.add)).performClick()
        composeRule.onNodeWithText(getString(R.string.name)).performTextInput("Test Profile")
        composeRule.onNodeWithText(getString(R.string.create)).performClick()

        // Select it
        composeRule.onNodeWithText(getString(R.string.none)).performClick()
        composeRule.onNodeWithText("Test Profile").performClick().assertExists()

        // Delete it
        composeRule.onNodeWithContentDescription(getString(R.string.delete)).performClick()
        composeRule.onNodeWithText(getString(R.string.delete)).performClick()
        composeRule.onNodeWithText("Test Profile").assertDoesNotExist()
    }
}

# Changelog

## Unreleased

## [OwlSwitch 3.80 Beta](https://github.com/irwitzer/OwlSwitch/releases/tag/v3.80-beta) - 2027-01-02 - Pre-Release

### OwlSwitch 3.80

- Keep ANC and Multipoint on one eligible control session. Follow media routing across headsets, retain the previous target during pauses and switch to another available session after disconnection. Match the app's ANC, Normal, Transparency button order.
- Replace periodic notification routing checks with shared Android callbacks. Limit output checks during transfers and reduce codec and speaker queries on visible screens.

### OwlSwitch 3.79

- See the current noise mode and connected visible Multipoint sources in the collapsed notification group.
- Identify each control row by its device and function. Neutral icons follow the system theme, with a fixed teal check beside active icons. Expand an individual notification for larger controls and full mode labels.

### OwlSwitch 3.78

- Open Multipoint with a short slide from the right. Switching pages keeps a single footer and removes the vertical expansion while loading sources.
- Show illustrations for laptops, desktops, TVs and unidentified audio sources in Multipoint.

### OwlSwitch 3.77

- Use the same layout, colors and transitions in the OwlSwitch Multipoint and OwlOut audio output dialogs. Multipoint shows the selected headset below the title and marks connected, pinned and unpaired sources.
- See progress on the selected source while switching or disconnecting.

### OwlSwitch 3.76

- Distinguish the OwlSwitch Multipoint tile and the OwlOut audio output tile by their new owl icons. OwlOut lights up when an external media output is available.
- Find OwlOut under Audio output dialog and add either tile from Quick access.

### OwlSwitch 3.75

- Start the built-in demo without granting Nearby devices access. OwlSwitch only starts the connected-device foreground service when Bluetooth access is available.

### OwlSwitch 3.74

- Public APKs use a dedicated OwlSwitch application ID and signing key, so OwlSwitch can be installed alongside OpenSCQ30. Local development builds keep their previous identity.
- Device ratings now use Basic and Extended. The Sport X20 keeps its tested Multipoint controls.

### OwlSwitch 3.73

- New installations open Controls with the Petrol accent, Ember background and Stars artwork. The app follows the system theme and starts in German on German devices or English otherwise.
- Auto-connect, background connections, persistent connection status and the OwlSwitch audio output dialog are enabled on new installations. Android permissions still apply.
- Quick presets are now optional under **More → App settings → OwlSwitch Lab**. New installations enable Lab and A2DP codec selection. Quick presets, Multipoint Beta and device investigation start off.
- About OwlSwitch now explains the beta status, the Android 17 recommendation and the differences from OpenSCQ30.

### OwlSwitch 3.72

- On Android 17 and later, tap the chain to connect a paired device directly. Confirm access to that device once if Android asks. A failed direct connection leaves Bluetooth settings optional.
- BOOM 2 requests audio as soon as the wake command is queued. Power and audio confirmation stay independent.

### OwlSwitch 3.71

- Swipe between devices in **Sound**, **Controls** and **More** with the same selection. Sound shows noise control, effects, presets and EQ in that order where supported. Released controls can be reacquired directly.
- Choose BOOM 2 presets in Sound or Controls. The app checks the selected preset with the speaker.
- Preview actual preset curves, expand long lists, and save, rename or delete custom curves. Large text and narrow screens use adaptive controls.
- Find remote power beside the device name. Basic devices now open the same expandable info sheet. Select 4 Go can display battery segments when Android has no percentage.

### OwlSwitch 3.68

- Browse connected devices in **More** and **Controls** with one shared selection. Reach app settings, appearance, backups and the shared source list without a device.
- Arrange and hide control cards per device under **More → Edit control cards**. BOOM 2 has separate speaker, sound profile and alarm cards.
- Use **Battery & details** and **Automation & sounds** for device information and behavior. Use reported percentages or known scales for battery indicators.
- Show up to six saved shortcuts on the disconnected home screen. Check for a media link after remote wake or taking controls from the device list. On supported Android versions with a companion association, request a connection without opening settings.
- Prepare a feedback template in **About OwlSwitch** without collecting logs.

### OwlSwitch 3.65

- Drag the Controls info sheet up or tap **Battery & device**. The title moves into the header as the sheet opens. Left and right earbuds appear side by side, with the case below. Devices that report one battery get a single gauge.
- The Bluetooth codec row shows **Change** when switching is available and **Details** otherwise. Device information is grouped below the available controls.
- Refresh translated device values when the app language changes during a connection.

### OwlSwitch 3.61

- Keep separate control sessions for multiple devices, including two headsets of the same model. Release them individually, when leaving OwlSwitch or after a configurable idle period. The Multipoint tile can use an existing control session without a local media link.
- Open Backup & restore from App settings. Local and Google Drive copies have independent schedules. Use the Drive app to save and open files, link a file for one-tap updates and verify writes by reading them back. Android can run weekly backups in the background.
- Wake a UE BOOM 2 from standby or put it to sleep directly from its device card.
- Tap or drag the Controls information sheet to expand Battery & device. Page changes use shorter transitions, and portrait screens support upside-down use.
- Reduce repeated device reads, image decoding and widget work. Add an optimized local build option and update the Marshall Acton illustration.

### OwlSwitch 3.50

- Release or take device control with the cross next to the Bluetooth link in Devices or Controls. The two buttons act independently.
- A UE BOOM 2 can request playback from the last player through OwlSwitch while the UE app is stopped. Audible playback and the fallback tone are not guaranteed. Enable Music alarm on one Android device and allow exact alarms and notifications. Stop playback from the notification.
- Use two digits after the version separator.

### OwlSwitch 3.4.19

- Start the Sport X20 finder once per tap. OwlSwitch no longer cuts off the tone every second. Stop remains available during startup. The app checks whether the earbuds report silence and warns when it cannot confirm the stop.

### OwlSwitch 3.4.6

- Show separate controls for Bluetooth and device control in the dashboard. Keep released controls out of foreground and background auto-connect for the current process.
- Discover system audio outputs on Android 11 and later, request Nearby devices access on demand and confirm transfers without pausing playback.
- Open Android settings after a rejected or timed-out direct connection request.
- Keep speaker-wide disconnection separate from the local chain button. Motion Boom can disconnect every source at once.

### OwlSwitch 3.4.3

- Clear stale output state in device details when Bluetooth disconnects. Distinguish releasing local controls from disconnecting a Multipoint source.

### OwlSwitch 3.4.2

- Prefer the BOOM 2 battery reading over Android’s estimate, retry standby reads after a profile change and add speaker artwork.
- Identify the selected Samsung output when the system reports two distinct named speakers.

### OwlSwitch 3.4.1

- Add BOOM 2 remote power, battery, firmware and four sound profiles.
- Repeat Sport X20 finder pulses until Stop or leaving the screen. A side tap starts immediately.
- Release controls from the active device while keeping Bluetooth audio connected. Remove the ambiguous disconnect action above the device list.
- Open Bluetooth settings directly if neither Android nor the active headset can disconnect the requested device.
- Skip the custom picker when Android cannot transfer directly and remove the extra startup tagline.
- Add an optional OwlSwitch media output picker and a separate Quick Settings tile. Keep the system picker as the default.
- Open the current output in the Multipoint tile and mark it in the device list. Back returns to the list.
- Match companion device addresses regardless of letter case for Android 17 reconnects. Clear pending state on return from Bluetooth settings.
- Apply the selected background and graphic to the disconnected home screen and center the app label on More.

### OwlSwitch 3.4

- Move the device indicator beside the Controls title and compact the device cards. Tap the checked speaker to select an output or the chain to manage Bluetooth.
- Use the page background behind titles and put the Bluetooth codec value on its own line.
- Share Multipoint sources, names, icons, visibility and ordering across headsets. Removing an entry leaves hardware pairings intact. Use Add back to restore it.
- Connect Google Drive on demand for backups in My Drive → OwlSwitch. Local backups, existing archive imports, optional passwords and independent weekly schedules remain available.

### Project maintenance

- Use `main` for OwlSwitch development. Combine Android, Rust and formatting checks in one workflow and make the ARM64 debug build optional.
- Publish the device catalog with verified support levels and check it against the drivers on every change.

### OwlSwitch 3.3

- Pulling down on the Controls cards now returns to the first card before expanding the picture. Dragging the header still adjusts the picture directly.
- Header artwork now extends behind the entire action row.

### OwlSwitch 3.2

- Swipe across the expanded or compact Controls header to browse devices while playback stays on the selected output. The speaker opens Android’s output picker in Controls and Devices.
- Disconnect or reconnect an individual Bluetooth device from either screen. Where Android requires system settings, OwlSwitch checks the result on return.
- The Bluetooth codec dialog now shows the connected profiles and other known capabilities. With codec switching enabled in Lab, select an available codec in one tap and wait for confirmation from Android.

### OwlSwitch 3.1

- Find the project version, bug reports, device support guidance and OpenSCQ30 credits together under More. The bundled license notices now identify each listed component. Returning from a license document keeps your place on the page.

### OwlSwitch 3.0

- Cycle through connected devices, choose media output independently and open controls for call-only connections. Android may require confirmation in the system output panel.
- Keep dashboard order, quick presets, notification slots and EQ profiles separate for each physical product. Existing model-wide profiles are copied to each saved device.
- Preview changes before saving a preset, hide or reorder presets, and confirm unsaved edits. Removing a device also removes its local customization.
- Back up locally or to Google Drive, optionally with a password. Schedule both destinations independently. Review paired devices and create a local recovery point before replacing settings.
- Keep Multipoint notification targets stable, clear old retry messages, and offer optional startup after reboot. Hide the demo after adding a product.
- Customize colors and header art, access app settings from More, and browse licenses and acknowledgments. Load product images off the main thread.

### OwlSwitch 2.20.0

- Customize the dashboard per device. Move the version to More, keep prompt tones last by default and show verified battery readings or device info.
- Remove Android media volume controls, including old profile actions. Keep equalizer gains and hardware key assignments. Preview and edit explicit quick preset values.
- Separate active, selectable and documented A2DP codecs. Add an opt-in switch test with status confirmation and a delayed recheck.
- Offer only eligible Multipoint destinations in the tile and action notifications. Follow a single confirmed playback device. Require explicit removal and reject incomplete source lists.
- Explain standard Bluetooth service evidence, add guided observations, guarded status reads and an optional report preview. Keep experimental features in OwlSwitch Lab.
- Fix the CLI Neutral snapshots, Android lint errors and Kotlin formatting checks.

### OwlSwitch 2.19.0

- Rename the app, Quick Settings tile, notifications, prototype and backup files. Preserve existing settings, Android identities and archive imports.
- Handle the Android tile preferences action in the main activity.
- Keep Android device details and service checks accessible after model setup. Offer basic controls and a retry when a model connection fails.

### 2.18.0

- Add a Quick Settings tile for Multipoint and saved devices. Share permission, pairing and audio connection handling between the tile and the app.
- Split notifications into independent categories for source switching, noise control and service status. Reject stale session actions.
- Show a floating drag preview, move neighbouring sources and highlight edit and delete targets. Compact the Multipoint list and make the last disconnect warning optional.

### 2.17.0

- Add a cancellable basic-mode check for paired audio devices. Show cached and live services, validated GATT readings and three generic illustrations. Include call-only and LE audio connections in device discovery.
- Share speaker status, equalizer and playback logic. Dispatch real and demo connections through one model table. Keep demo behavior independent of device serial numbers.
- Extract dashboard cards and the name editor. Retain speaker source names in settings archives. Exclude capability cache and local backup folder access from Android transfers.
- Update the model generator and catalog tests. Export the seven missing multipoint trace events. Remove an obsolete UniFFI build override.

### 2.16.0

- Show the default EQ preset as Neutral, including on Motion Boom and Select 4 Go. Distinguish the German Flat preset and the action to reset bands to 0 dB. Preserve internal preset keys and curve data.

### 2.15.0

- Add the Select 4 Go speaker profile, artwork, settings, per-band EQ, playback control and a Wireshark decoder. Display the short development version in the tab bar.
- Add an Android output picker, local handoff label and optional Windows playback helper over authorized ADB. Track Samsung output changes with two connected speakers.

### Motion Boom A3118

- Add the A3118 model, speaker dashboard, nine-band EQ, playback takeover beta, volume, BassUp, prompts, timer and confirmed power-off action. Document measured limits and add an opt-in Wireshark decoder.

### Wireshark

- Decode known Soundcore command identifiers in wire order, validate bounds and optional checksums, and inspect multipoint sources. Add passive ATT support, bounded RFCOMM fragment handling and synthetic Android HCI regression tests.

### Interface prototype

- Try a standalone German browser demo with drag or tap switching, a pinned audio source, failure and retry, sound profiles, button assignments and simulated device setup. The browser remembers the chosen start tab across reloads when storage is available.

### Early Android builds

- Restore default multipoint actions. Allow no pin, per-headset visibility, drag sorting, explicit disconnect and guided source selection.
- Add a basic device page, Bluetooth service checks and route-guarded media controls.
- Add versioned manual and weekly backups, restore preview, corruption checks and confirmed app reset.

- Browse connected and paired audio devices by Android alias. Confirm a model suggestion or save a basic audio status entry. Show model artwork and smaller masked addresses.
- Reorder multipoint tiles directly, remember horizontal position per headset and use extra tablet width. Check source state before each command, recognize late success and retry failed recovery once. Guide pairing of an additional source.
- Show the power-off timer on the dashboard and place Both first in gesture controls. Remove the app-generated error sound.
- Use a separate connection notification channel and opt into a persistent notification for normal in-app use. Android foreground service requirements still apply to background mode.

- Switch between English and German and choose halo or wave artwork. Find device controls under More, with a single Sound tab and a monochrome notification owl.
- Detect existing Android audio links, reorder secondary sources and retain the recovery target when retrying. Keep failures inline and remove success popups.
- Assign compatible gestures to both earbuds, choose modes to cycle through and group preset values. Prevent activation of empty or conflicting snapshots. Confirm log exports.

- Reconnect saved devices directly from the disconnected screen, add another model or start a separate demo.

- Keep the main audio source visible while scrolling, remember tile order and offer pinning by long press. Replace the duplicate connection editor with inline actions.
- Wait for a free audio slot before switching. Show persistent failures, offer one recovery attempt, and play an optional Bluetooth error cue.
- Highlight connected audio devices during setup. Refresh the launcher icon, settings, battery details, gestures, notification controls and preset cards.

- Choose a launch tab under **Mehr → Startansicht**. The default is **Übersicht**.
- Switch the secondary audio source by drag or tap, pin the primary source. Edit local names and icons.
- Adjust sound modes and equalizer bands from the new dashboard and sound tab. Keep advanced editors accessible through **Alle Einstellungen**.

- Activate the second notification preset even when the first slot is empty. Expose preset switches to accessibility services.
- Test switching the second Sport X20 connection in demo mode.
- Load the native session on demand and reduce repeated settings and widget updates.
- Recover from cancelled requests and failed writes. Keep the last complete peer list while receiving a new live update.
- Export timed connection events from debug builds with an explicit ADB target. See the [setup guide](docs/bluetooth-tests.md#collecting-evidence).

### General

#### Features

- Add macOS support (beta)
- Add support for Soundcore Space 2 (D1402)
- Add Soundcore Liberty 4 NC dual connections, ldac, and sound mode cycle

#### Fixes

- Fix Soundcore Motion+ connection issues on Windows

## v2.13.0

### General

#### Features

- Add support for Soundcore Q11i
- Add support for Soundcore C30i
- Add support for Soundcore AeroClip
- Add support for Soundcore Liberty 4
- Add alarms and "Auto-switch Once Asleep" settings for Soundcore Sleep A30

#### Fixes

- Show a message in the Equalizer category when only one earbud is connected indicating that the equalizer settings are only available when both earbuds are connected.
- Don't show case battery level with nonsensical value when unavailable

### GUI

#### Features

- When adding a new device, you can now search by model name (for example, a3957 for Soundcore Liberty 5)
- Add setting to force light/dark theme, overriding the system setting

### Android

#### Fixes

- Fix bluetooth permission issue on Android 11 and older

## v2.12.0

### General

#### Features

- Add support for Soundcore Sleep A30
- Add support for Soundcore Life P2 Mini
- Add surround sound for Soundcore P30i

#### Fixes

- Disabling Soundcore P31i spatial audio messes up EQ

## v2.11.0

### General

#### Features

- Add support for Soundcore C50i

#### Fixes

- More closely match the official Soundcore app's behavior when modifying equalizer
- Fix many devices having incorrect equalizer presets
- Fix issue preventing connection with newer firmware versions for some devices

### GUI

#### Fixes

- Equalizer sliders not showing negative sign in the exclusive range -1 to 0

### Android

#### Features

- Add widget option for compact layout (WIP)

#### Fixes

- Use dynamic colors (Material You) for widget

## v2.10.1

### General

#### Fixes

- Soundcore Space One Pro equalizer not working

## v2.10.0

### General

#### Features

- Add support for Soundcore P31i and R60i NC
- Add support for Soundcore V20i

#### Fixes

- Soundcore Liberty 5 equalizer not working

## v2.9.0

### General

#### Features

- Add support for Soundcore Sport X20
- Add support for Soundcore Liberty 4 Pro
- Add option to remove devices from dual connections

#### Fixes

- Rename "Soundcore Life Q30" to "Soundcore Q30 / Life Q30" to indicate that both names refer to the same device
- Fix Soundcore Liberty 5 gaming mode not working
- Fix Soundcore P40i Equalizer not working

### GUI

#### Features

- Add Ctrl+F key bind to select search text input when relevant
- Add Ctrl+, key bind to open settings
- Add Escape key bind to close dialogs

#### Fixes

- Buttons that open the context drawer should instead toggle it

### CLI

#### Documentation

- Add man page

### Android

#### Fixes

- Add category icons for dual connections and limit high volume

#### Build

- The gradle build script now makes use of flavors rather than manually recreating them with profiles. What this means for packagers is that the build command is now `./gradlew assembleArm64-v8aRelease` rather than the now outdated `assembleRelease-arm64-v8a`, and the output file is located at `app/build/outputs/apk/arm64-v8a/release/app-arm64-v8a-release.apk`.
- Remove universal apk

## v2.8.2

### General

#### Fixes

- Soundcore Space A40 equalizer not working

## v2.8.1

### General

#### Fixes

- Dual connections not working with some devices
- Soundcore Space A40 sound modes fail to set properly and lead to the UI being desynchronized from the device
- Soundcore Space A40's adaptive noise canceling setting is now read only, since the setting is changed by the device automatically and not by the user.

## v2.8.0

### General

#### Features

- Add support for dual connections on all relevant devices
- Add Voice Prompt, Low Battery Alert, and LDAC for Soundcore Space Q45
- Add LDAC for Soundcore Liberty 2 Pro+, Liberty Air 2 Pro, and Liberty 3 Pro
- Add support for Soundcore Liberty 2 Pro. A known issue is that while the device will remember EQ settings between reconnects, the UI won't, and will show the default EQ settings after a reconnect. This will likely never be fixed in OpenSCQ30, since it's due to weirdness with this specific device that I don't want to bother working around.

#### Fixes

- Error connecting to devices with serial numbers containing non-hexidecimal characters
- Soundcore Liberty 2 Pro+ was incorrectly labeled as Soundcore Liberty 2 Pro
- Another attempt at fixing Soundcore Motion+ connection issues. I don't think it's likely to succeed, but worth a try.
- Don't show Soundcore P30i/R50i NC's Gaming Mode on older firmware versions that don't support it
- Remove ANC Personalized to Ear Canal setting for Soundcore Liberty 5, since the device doesn't actually support that setting
- Battery level for a disconnected earbud is displayed as 2550%

### CLI

#### Features

- Add `-v` through `-vvvv` for varying levels of verbosity as an alternative to setting `RUST_LOG`.

#### Fixes

- `RUST_LOG` was ignored, leading to the log level not being configurable
- Deprecate `--debug-errors`, since I don't think it ever makes sense to use it but not `-v`

## v2.7.0

### General

#### Features

- Add support for Soundcore Liberty 3 Pro (A3952)
- Add support for Soundcore Space One Pro (A3062)
- Add LDAC toggle for relevant devices. If I missed a device that supports LDAC, please open an issue.

#### Fixes

- Error connecting on Linux (br-connection-busy)
- On Linux, when multiple bluetooth adapters are availabe, don't give up if there is an error with only one of them
- For devices with wind noise suppression, the device not be in normal mode while toggling wind noise suppression, so if you were to toggle it while in normal mode, it would first switch to noise canceling, toggle it, and then switch back. This 3 step process was unnecessarily being done while in transparency mode as well, despite it being possible to it in one step. This is now fixed, so the 3 step process is only done for normal mode.

### Android

#### Fixes

- Decrease height of widget title bar so that more settings fit without having to scroll
- Crash when a bluetooth device with a null name is paired

## v2.6.2

### Android

#### Fixes

- Widget crashes in release builds
- Crash on add device screen when there is an error getting bonded devices

## v2.6.1

### Android

#### Fixes

- Preferences UI randomly stops working in release builds
- Filter out spam log messages from Copy Logs to Clipboard

## v2.6.0

### General

#### Features

- New logo (thanks to Luca Pio Valerio)

#### Fixes

- Parse error when connecting to Soundcore P40i in some situations

### GUI

#### Features

- Update libcosmic, enabling [IME](https://en.wikipedia.org/wiki/Input_method) support

#### Fixes

- Update pop-os/iced, which has been rebased on iced 0.14, fixing various issues
- Enable Hebrew and Egyptian Arabic languages now that the crash when using RTL languages has been fixed in pop-os/iced

### Android

#### Features

- Redesign app (thanks to Luca Pio Valerio)
- Add option to force light/dark theme
- Add option to disable Material You

## v2.5.1

### Android

#### Fixes

- Notification quick preset buttons activate the wrong quick preset

## v2.5.0

### General

#### Features

- Add support for Soundcore Liberty 5

### GUI

#### Fixes

- Resizing causes window to freeze on x11
- Crash when running with ICED_BACKEND=tiny-skia on x11
- Attempt at fixing connection issues for Motion+ and Liberty 2 Pro

### Android

#### Fixes

- Add device not working on Android 12 and older
- Widget radio button label color ignoring light/dark theme

## v2.4.0

### General

#### Features

- Add power off action for Soundcore Motion+

### GUI

#### Fixes

- Temporarily disable Hebrew language due to text rendering related crash

### Android

#### Fixes

- Crash when adding a device on android 12

#### Fixes

## v2.3.1

### Android

#### Fixes

- Adding a device should automatically refresh the device listing

## v2.3.0

### General

#### Localization

- Add Hebrew translations (thanks to Lotzi)
- Update Japanese translations

### Android

#### Features

- Add widget for connecting to devices and displaying a configurable setting

#### Fixes

- Attempt to fix crash on some android versions when adding a device

## v2.2.1

### General

#### Fixes

- Bluetooth not working at all on Windows

## v2.2.0

### General

#### Features

- Add support for Soundcore Space One
- Add support for Soundcore P20i / Soundcore P25i / Soundcore R50i
- Add support for Soundcore P40i (thanks to JessFairbairn)

#### Fixes

- Fix bluetooth adapters other than the default one being ignored on Linux

## v2.1.0

### General

#### Fixes

- Changing from transparency mode to normal mode with the Soundcore Space A40 no longer makes unnecessary intermediate steps, selecting noise canceling along the way

#### Packaging

- Added just recipes for building and outputting files to `./build-output/` for stability, so that when the process changes, fewer changes are required on packagers' end. See the build group when running `just --list` in the project root.
- Added fast release build profile for packages that build from source on the user's machine (AUR, etc.). This cuts the build time in half (or more with more cpu cores) by using thin LTO instead of fat. When it's 1 build per 1 user instead of 1 build per total number of users, build time matters a lot more.
- `just install` no longer builds as well. Since there are multiple build options now, it shouldn't force a specific one. Also, a pkgbuild from an AUR comment had a patch to remove the build from `just install`, which will now be unnecessary.

### CLI

#### Features

- Add proper --help text with examples
- Add `openscq30 list-models` command to list supported device models (and importantly, their names, so that one can discover that Soundcore Life Q30's device model is SoundcoreA3028 for example). This makes `openscq30 paired-devices add` usable.

#### Fixes

- Fix `openscq30 device list-settings`'s `--no-categories` flag having opposite effect when `--json` is used
- Crash in `openscq30 device list-settings` when a setting is not present (such as when firmware is old and doesn't support a feature)

### Android

#### Fixes

- Missing page transitions when pairing a device

## v2.0.1

### General

#### Fixes

- Soundcore Space A40 case battery should be out of 10
- Soundcore Space A40 sound modes not working

### Android

#### Packaging

- Separate building for different cpu architectures into their own gradle tasks so when building for a specific one, you don't have to build the rust code for all.
- Fix timestamps of locale files breaking reproducible builds

## v2.0.0

This includes all changes since v1.19.3. For those that have been using the beta versions, there have been no notable changes since v2.0.0-beta7.

### General

#### Breaking Changes

- Custom equalizer profiles are now device specific. Legacy equalizer profiles can be migrated after connecting to a device.
- Quick presets are now stored in a different format, and no automatic migration is available, so they must be re-created.
- Device model auto detection is removed, so you now need to select the device model when connecting.

#### Features

- All clients now share the same database format, so it is possible to share the sqlite file amongst them.
- Connecting to a demo device is now a runtime option rather than compile time. As an exmaple of what this can be used for, exporting a custom equalizer profile without physically having your device with you is now possible.
- Quick presets now include any setting available for the device rather than having to add support for each setting individually.
- Add support for new devices
    - Soundcore Q20i
    - Soundcore A20i
    - Soundcore R50i
    - Soundcore Liberty 4 NC
    - Soundcore Space Q45
    - Soundcore Motion+
    - Soundcore P30i
- Show case battery level for relevant devices
- Add toggles for Gaming Mode, Sound Leak Compensation, Surround Sound, Auto Play/Pause, Wearing Tone, Touch Lock, Low Battery Prompt, and Wearing Detection

#### Localization

- Add German translations (thanks to Ireozar)
- Add Turkish translations (thanks to ozer4 and Ferry7466)
- Add Japanese translations

### GUI

#### Breaking Changes

- To migrate legacy equalizer profiles, see the Legacy Equalizer Profile Migration tab after connecting to a device.
- Rewrite using [libcosmic](https://github.com/pop-os/libcosmic)
- Executable renamed from openscq30_gui to openscq30-gui

#### Features

- Add settings page with option to change preferred language. Use this if you want OpenSCQ30 to be in a different language than the one your operating system is set to.

#### Packaging Changes

- GTK4 and libadwaita are no longer required
- [cosmic-icons](https://github.com/pop-os/cosmic-icons/) is required on Linux

#### Fixes

- On Windows, a terminal window will no longer be shown unless openscq30-gui is launched from the terminal. This change is made to match behavior on Linux.

### CLI

#### Breaking Changes

- All commands have changed, so any scripts making use of the CLI will need to be updated
- Executable renamed from openscq30_cli to openscq30

#### Features

- Add support for custom equalizer profiles
- It is now possible to set/get multiple settings all in one go, rather than having to invoke openscq30_cli multiple times. This improves performance by only connecting once rather than once per get/set.
- Flag for JSON output

### Android

#### Breaking Changes

- To migrate legacy equalizer profiles, see the Legacy Equalizer Profile Migration menu after connecting to a device.

#### Features

- Add support for [per-app language preferences](https://developer.android.com/guide/topics/resources/app-languages)

#### Packaging

- Protobuf is no longer used, so `protoc` is no longer needed when building
- The APK is now split by ABI to reduce file size (in particular, to avoid coming close to the IzzyOnDroid 30MB file size limit). The universal APK is still available, however.

### Web

- Removed web application due to it being impossible to support some devices on this platform. The v1 branch will continue to be available at the same URL for the foreseeable future.

## v2.0.0-beta7

### General

#### Features

- Add support for Soundcore Motion+
- Add support for Soundcore P30i
- Show battery level as percentage

#### Fixes

- Soundcore R50i NC should not have transparency modes
- Soundcore R50i NC had manual and automatic nosie canceling mixed up, causing various issues
- Gaming mode not working on devices other than Soundcore Liberty 4 NC

#### Localization

- Update Turkish translations (thanks to ozer4 and Ferry7466)
- Update German translations (thanks to Ireozar)
- Update Japanese translations

### GUI

#### Features

- Add settings page with option to change preferred language. Use this if you want OpenSCQ30 to be in a different language than the one your operating system is set to.

### CLI

#### Features

- Show battery level as fraction (for example, 2/5 instead of 2)

### Android

#### Features

- Add support for [per-app language preferences](https://developer.android.com/guide/topics/resources/app-languages)

## v2.0.0-beta6

### General

#### Features

- Show case battery level for Life Note 3, Space A40, Life Note 3S, and Liberty 4 NC
- Add gaming mode toggle for Life Note 3, Space A40, Life Note 3S, Liberty 4 NC, and R50i NC
- Add sound leak compensation toggle for Liberty 4 NC
- Add surround sound toggle for Liberty 4 NC
- Add auto play/pause toggle for Liberty 4 NC
- Add wearing tone toggle for Liberty 4 NC
- Add touch lock toggle for Liberty 4 NC
- Add low battery prompt toggle for Liberty 4 NC and R50i NC
- Add wearing detection toggle for Life Q35, Life 2 Neo, Life Note 3, Life Note 3S, and Liberty Air 2 Pro
- Add battery level for Space Q45
- Add button configuration for Space Q45

#### Localization

- Add more Turkish translations (thanks to ozer4)

## v2.0.0-beta5

### General

#### Features

- Add support for Soundcore Liberty 4 NC
- Add support for Soundcore Space Q45

#### Fixes

- Disable HearID when modifying the equalizer, since HearID is not shown in the UI and it overrides the equalizer
- Soundcore A20i incorrectly displaying buttons as disabled in some situations
- Soundcore Life Note 3s button configuration displaying incorrect button actions

#### Localization

- Add German translations (thanks to Ireozar)
- Add Turkish translations (thanks to ozer4)

## v2.0.0-beta4

### Android

#### Fixes

- Crash when connecting to a disconnected device
- Crash when viewing device information tab for Soundcore Development Information

## v2.0.0-beta3

### General

- Add Codeberg mirror: https://codeberg.org/Oppzippy/OpenSCQ30

#### Features

- Add Reset Buttons to Default action

#### Fixes

- Button configuration not working for various devices
- None option shown for buttons that can't have their actions disabled
- Equalizer settings shown when only one earbud is connected
- Soundcore R50i NC missing TWS status in device information category

### GUI

#### Fixes

- Connecting to a powered off device, canceling before it times out, and connecting to a second powered on device will no longer disconnect from the second device when the connection to the first times out.

#### Localization

- Weblate is now used for translations using Codeberg's instance: https://translate.codeberg.org/projects/openscq30/

## v2.0.0-beta2

### General

#### Fixes

- R50i NC sound modes not working
- Life Q30 not working with firmware version 05.19

### GUI

#### Fixes

- Missing search icon on windows

## v2.0.0-beta1

### General

#### Breaking Changes

- Custom equalizer profiles are now device specific. Legacy equalizer profiles can be migrated after connecting to a device.
- Quick presets are now stored in a different format, and no automatic migration is available, so they must be re-created [1].
- Device model auto detection is removed, so you now need to select the device model when connecting [2].

[1] For anyone curious about the reason that automatic migration is impractical: Quick presets were made device specific in v1 by using information only retrievable over BLE, but I wanted to entirely move over to RFCOMM only for v2, so it is now not possible to determine which quick preset goes with which device.

[2] This is a minor inconvenience for the user, but makes it easier to potentially add support for devices from other manufacturers in the future.

#### Features

- All clients now share the same database format, so it is possible to share the sqlite file amongst them.
- Connecting to a demo device is now a runtime option rather than compile time. As an exmaple of what this can be used for, exporting a custom equalizer profile without physically having your device with you is now possible.
- Quick presets now include any setting available for the device rather than having to add support for each setting individually.
- Add support for new devices
    - Soundcore Q20i
    - Soundcore A20i
    - Soundcore R50i

### GUI

#### Breaking Changes

- To migrate legacy equalizer profiles, see the Legacy Equalizer Profile Migration tab after connecting to a device.
- Rewrite using [libcosmic](https://github.com/pop-os/libcosmic)
- Executable renamed from openscq30_gui to openscq30-gui

#### Packaging Changes

- GTK4 and libadwaita are no longer required
- [cosmic-icons](https://github.com/pop-os/cosmic-icons/) is required on Linux

#### Fixes

- On Windows, a terminal window will no longer be shown. This change is made to match behavior on Linux.

### CLI

#### Breaking Changes

- All commands have changed, so any scripts making use of the CLI will need to be updated
- Executable renamed from openscq30_cli to openscq30

#### Features

- Add support for custom equalizer profiles
- It is now possible to set/get multiple settings all in one go, rather than having to invoke openscq30_cli multiple times. This improves performance by only connecting once rather than once per get/set.
- Flag for JSON output

### Android

#### Breaking Changes

- To migrate legacy equalizer profiles, see the Legacy Equalizer Profile Migration menu after connecting to a device.

### Web

- Removed web application due to it being impossible to support some devices on this platform

## v1.19.3

### General

#### Fixes

- Add missing mac address prefix 88:0E:85

## v1.19.2

### General

#### Fixes

- A3936 packet parsing issues
- Connection issues on Windows when a device is paired with multiple bluetooth adapters

## v1.19.1

### General

#### Fixes

- Fix newer Life Q30's failing to connect due to parsing error

## v1.19.0

### Android

#### Features

- Add button in settings to copy logs to clipboard for bug reports

## v1.18.1

### General

#### Fixes

- Fix serial number not being retrieved for some devices, leading to quick presets not working

## v1.18.0

### General

#### Fixes

- Incorrect button action implementation for all devices. Setting actions somewhat worked, but existing actions were parsed incorrectly.
- Life Note 3 (A3933) sound mode changes by pressing a button on the device not being handled
- Space A40 (A3936) button action packet serialization mistake
- State update packet parse error when the right earbud is the TWS host device

### GUI

#### Fixes

- Connect using BR/EDR instead of BLE. All Soundcore devices support BR/EDR, but only some support BLE.

### Android

#### Features

- Improve pairing process. Scanning is no longer necessary.
- Add setting to disable mac address filter for device listing.

#### Fixes

- Connect using BR/EDR instead of BLE. All Soundcore devices support BR/EDR, but only some support BLE.

## v1.17.0

### Android

#### Features

- Added button for scanning for devices without any filters. Useful for devices with names not containing "Soundcore".

### Web

#### Features

- Added button for scanning for devices without any filters. Useful for devices with new mac address ranges.

## v1.16.1

### Android

#### Fixes

- Fix devices with names containing "soundcore" (lowercase s) rather than "Soundcore" not showing up in the listing.

## v1.16.0

### General

#### Features

- Add Game Mode button action

#### Fixes

- Fix service not found error on Linux unless `bluetoothctl connect` was manually run

## v1.15.0

### General

#### Fixes

- Add missing soundcore mac address ranges for device detection
- Prioritize filtering by GATT service id rather than mac address, since new mac address ranges are showing up. This isn't possible (or implemented yet) on every client, however.
- Various Space A40 issues that prevented it from working at all

### CLI

#### Features

- Add support for all existing sound modes

## v1.14.1

### General

#### Fixes

- Fix Space A40 (A3936) state update packet parsing

## v1.14.0

### General

#### Features

- Add support for Space A40 (A3936)
- Add support for Vortex (A3031)

#### Fixes

- Fix Liberty 2 Pro (A3930) packet parse error

### GUI

#### Fixes

- Quick presets resetting to default values
- Sound mode options unsupported by the device visible in quick presets

### Android

#### Fixes

- Rename General menu to Sound Modes

## v1.13.1

### GUI

#### Fixes

- Remove broken gtk binding that was ignored and had no effect other than a critical log message

## v1.13.0

### General

#### Build

- Replace `cargo-make` with `just`

### GUI

#### Features

- Add custom equalizer profile importing/exporting

#### Fixes

- Fix some circumstances where the volume adjustments matching a custom profile would be selected, but the dropdown would not show the profile as selected
- Custom equalizer profile sorting is now case insensitive
- Icon colors now adapt when using dark theme
- Write config file to temp file first before overwriting to work around potential data loss if writing is interrupted
- The config file is no longer overwritten with the exact same content during every application startup

### Android

#### Features

- Add custom equalizer profile importing/exporting
- Show the title of the current screen rather than the device's name in the header bar
- New color scheme generated from logo color

#### Fixes

- To resolve inconsistent transition animations, use slides everywhere
- Custom equalizer profile duplicate detection issues

### Web

#### Features

- Add custom equalizer profile importing/exporting
- There is now a dropdown menu to select light/dark mode in addition to the default option of following the system preference

#### Fixes

- Accesibility issues

## v1.12.0

### CLI

#### Features

- Add shell completions: `openscq30_cli completions`

### Android

#### Features

- Add option to auto connect to paired devices  
  In order to implement this, the companion device API is now used, which means connected devices will no longer be listed by default. They must first be paired with the app. This was necessary to gain permission to start foreground services from the background, which is necessary for auto connect to work.

## v1.11.0

### Android

#### Features

- Add custom button settings
- Reorganize UI to allow for more than 5 total settings pages

### Web

#### Features

- Add custom button settings
- Improve layout on larger screens

## v1.10.6

### General

#### Fixes

- Feature not supported error when changing ambient sound mode cycle even when the feature is supported

### GUI

#### Fixes

- Custom noise canceling option sometimes not visible when it should be, and sometimes visible when it shouldn't be
- Rename button action "Trans" to "Ambient Sound Mode", since that's what it does, cycles through ambient sound modes
- Devices other than Q30 potentially not working on Linux

## v1.10.5

### General

#### Fixes

- Fall back to default values when device is in an invalid state rather than failing to connect

## v1.10.4

### General

#### Fixes

- Fix A3933 and A3939 state update packet parsing

## v1.10.3

### Web

#### Fixes

- Device profile table cell overflowing, breaking layout

## v1.10.2

### Android

#### Fixes

- Various resource leaks when failing to connect to a device
- Edge case where events occur in unexpected order while connecting, causing it to hang

## v1.10.1

### General

#### Fixes

- A3933 equalizer not working

### Android

#### Fixes

- Immediate crash due to misconfigured proguard

## v1.10.0

### General

#### Features

- Support for A3945 (Note 3S), A3933 (Note 3), and A3939 (Life P3)

## v1.9.0

### General

#### Features

- Partial support for A3945, A3933, and A3939. Not ready for general use.

### CLI

#### Fixes

- Panic on exit due to nested tokio runtimes
- "get equalizer" returned values in the range of 0 to 255 rather than -120 to 135
- "set equalizer" accepted values in the range of -12 to 13 rather than -120 to 135

### Web

#### Fixes

- Noise Canceling showing on devices that should not have that option

### Android

#### Fixes

- Custom profiles sometimes not showing as selected despite the equalizer being set correctly

## v1.8.1

### Android

#### Fixes

- Add a few retries and a timeout when connecting to a device

## v1.8.0

### GUI

#### Features

- Add quick presets
- Add button keybinding settings
- Add hear id settings

#### Fixes

- Localize equalizer preset names

#### Dependencies

- Minimum gtk4 version increased to v4.12 (GNOME 45)
- Minimum libadwaita version increased to v1.4 (GNOME 45)

## v1.7.0

### GUI

#### Fixes

- Bluetooth initialization when launching the application will no longer block the window from showing

### Android

#### Features

- If you have more than one type of Soundcore device, they will now each have their own sets of quick presets. To avoid having this be a breaking change, any newly connected devices' quick presets will be initialized with your quick preset configuration prior to this release.

#### Fixes

- Fix settings not used by the connected device showing in quick presets
- Fix screen rotation causing disconnect
- Refresh device list when granting bluetooth permission

## v1.6.0

### General

#### Features

- Add experimental support for new devices: A3027, A3028, A3030, A3033, A3033EU, A3926, A3926Z11, A3930, A3931, A3931XR, A3935, A3935W, A3951
- Add support for custom transparency mode
- Add support for custom noise canceling mode
- Add device information tab

### Android

#### Fixes

- Fix notification buttons not working on API level 34 (Android 14)

### Web

#### Features

- Add loading indicator while in the process of connecting to device

## v1.5.2

### GUI

#### Fixes

- Fix non-soundcore devices showing in device list

### Android

#### Fixes

- Pull to refresh icon now follows color scheme
- No longer crashes on api level 34 (android 14 beta)

### Web

#### Fixes

- Disallow deselecting sound mode buttons

## v1.5.1

### Android

#### Fixes

- Fix noise canceling mode displaying in notification as $1Noise Canceling
- Fix text fields not being single line
- Fix equalizer remaining checked when moving between Quick Preset tabs

## v1.5.0

### GUI

#### Fixes

- Go back to device selection screen immediately when device disconnects

### Android

#### Features

- Added "Quick Presets", which enable changing ambient sound mode, noise canceling mode, and equalizer profile all together with the press of a notification button.

## v1.4.0

### General

#### Fixes

- Improve handing of device disconnects. How this is implemented varies by platform. The desktop GUI could still use some more work.

### Android

- Minimum Android API level increased from 24 to 26 (Android 7.0 to Android 8.0)

#### Features

- The bluetooth connection is now held by a service, so it can be kept open in the background. This is in preparation for having sound mode and eq profile buttons in a notification.

## v1.3.1

### GUI

#### Fixes

- Fix arm64 builds

## v1.3.0

### General

#### Features

- Allow modifying equalizer directly from a preset profile rather than having to switch the dropdown to Custom first
- Allow selecting a custom profile while a preset profile is selected rather than having to select Custom first

### Web

#### Fixes

- Fixed custom profile dropdown having incorrect aria label

## v1.2.0

### General

#### Features

- Add web client (requires Web Bluetooth, currently only supported by Chromium)
- Add equalizer visualization for all profile dropdowns
- Only show create custom profile button when a custom profile is not selected, and only show delete custom profile button when one is selected

#### Fixes

- Fix some Soundcore devices not being detected due to a previously unknown mac address prefix

### GUI

#### Features

- Add volume text input in addition to slider

### Android

#### Features

- Add dialog for replacing existing custom profiles without retyping the name

## v1.1.1

### Android

#### Fixes

- Fixed equalizer number input range being smaller than slider range

## v1.1.0

### General

#### Features

- Equalizer range increased from -6db-+6db to -12db-+12db

### GUI

#### Features

- Add light/dark mode support on Windows

#### Fixes

- Increased default height of window

## v1.0.0

Initial release

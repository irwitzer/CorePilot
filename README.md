# OwlSwitch

OwlSwitch is an Android development fork of [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Kyle Scheuing and contributors. See the [license](LICENSE.txt) (GPL-3.0-or-later). The launcher uses OwlSwitch and retains the upstream package namespace. Upstream links, screenshots and downloads below describe OpenSCQ30.

### Android controls

OwlSwitch updates existing installations with the same package and signing key. Keep your app data when installing an update. **More → App settings** contains startup, backup and experimental features. **More** also has language, appearance, licenses and links for reporting app issues or contributing device support to OpenSCQ30.

#### Devices and audio

Choose **Controls**, **Sound** or **Devices** as the start tab. Add a paired product under **Devices**. Long-press to reorder the list. The demo disappears when you add a real product and can be enabled again in app settings. Two products of the same model have independent names, dashboards, presets and EQ profiles. Removing a product deletes its local settings. Its Android pairing remains.

Swipe left or right anywhere on the **Controls** header to browse connected devices without changing audio output. Scroll up to collapse the product picture. Pull down on the cards to return to the first card before the picture expands. Drag the colored header directly to show or hide the picture at any scroll position. The compact header keeps the device name, connection status, position dots, available battery readings and actions visible. Each device remembers its own card position while you browse.

Tap the speaker in **Controls** or **Devices** for Android’s media output picker. A check mark identifies a confirmed route. On systems without the picker, OwlSwitch opens Bluetooth settings. Tap the codec to see the negotiated choices and Bluetooth profiles. Highlighted profiles are connected. Other labels indicate known support only.

Use the chain icon to disconnect or reconnect a single Bluetooth product without removing its pairing. Android 17 and later can handle this directly for associated companion devices. Otherwise, select the device in Android Bluetooth settings and return to OwlSwitch. After disconnecting from Controls, the dimmed product stays available for reconnection until you move away. **Disconnect controls** only ends the OwlSwitch session.

Bluetooth pairing, media audio and the device control session are independent. If the controls are busy, disconnect controls on the other phone or tablet, then retry. Leaving the app in the background does not release the session. Automatic startup after a reboot is optional and disabled by default.

For an unknown product, the [capability check](docs/adding-devices.md) can read Bluetooth services and standard values. A service identifier alone cannot confirm advanced features. Suggested models require confirmation. [Select 4 Go](docs/select-4-go.md) and [Motion Boom](docs/motion-boom.md) have dedicated drivers. The tested Motion Boom does not report a selectable list of remote sources.

#### Personalization and Multipoint

Use **More** to change the accent, header gradient and graphic. Reorder or hide dashboard cards separately for each product. Edit a quick preset by selecting individual settings or loading current values. **Apply** tests the selection on the device. **Save preset** stores it. Use the eye to hide a preset and the arrows or long press to change its position. Adjust media volume on Android or the product. **Neutral** keeps the original EQ preset. Resetting the editable curve sets the bands to zero.

Tap a Multipoint source to connect or disconnect it. Long-press to reorder, edit or request removal. Release a pin by tapping it again. A hidden source can still occupy a slot. If a switch fails, optional recovery tries to restore the previous connection. Starting a new switch supersedes pending recovery.

The **OwlSwitch** Quick Settings tile offers only devices with a controllable source list. Select the headset first when several qualify. Long-press opens OwlSwitch on systems that honor the tile preferences action. The Multipoint notification keeps up to three visible sources in saved order, omits the identified local source and marks connected targets. Noise controls and the persistent indicator have separate Android notification categories. **OwlSwitch Lab** enables optional Multipoint experiments, guided checks and [A2DP codec selection](docs/android-codecs.md).

#### Backup and restore

Use **More → App settings** to create a local or Google Drive backup. Choose a visible folder such as OwlSwitch in the Android file picker. A backup contains private device identifiers, names, profiles and settings. Password protection is optional. Keep the password in a safe place.

Enable weekly backups separately for either destination. The first copy is written during setup. Subsequent copies require changes and an open app after seven days. The local plan keeps the last ten automatic copies in the chosen folder. The Drive plan refreshes one selected document. A provider must grant persistent write access.

OwlSwitch accepts both `.owlswitch` and earlier `.corepilot` files. Pair products in Android before restoring. Review the list of matches and skipped devices. Confirmation replaces current settings and imports only matching products. A private local recovery point is created first. Reopen the app and check Android permissions and backup destinations. You can reset app preferences separately. A full reset removes local app data including the recovery point. External files and Bluetooth pairings remain.

See [Bluetooth test cases](docs/bluetooth-tests.md) for hardware verification.

### Interactive interface prototype

Open [interface/index.html](interface/index.html) locally in a modern browser. Drag the headphones or the active source onto a destination, or select it directly. The pinned source stays connected. Use the desktop controls or **Mehr → Verbindung simulieren** to try a slow response or the next connection failing. **Mehr → Ersteinrichtung testen** opens the simulated permission flow. Reload to reset simulated state. The browser remembers **Mehr → Startansicht** when local storage is available. **Demo zurücksetzen** clears this preference too.

The German prototype uses sample data and an illustrative product rendering. It never requests Bluetooth or changes system audio. The X20 curves come from the Rust module. The other models illustrate the navigation and do not claim hardware parity. To make a self-contained copy, run `python -I -B tools/package_interface.py ../OwlSwitch.html` with a new output path.

With Chrome and the Playwright package available to Node, run `node tests/interface.cjs` to exercise the prototype. Pass a standalone HTML path as an optional argument to test the packaged copy.

### Android development

Follow the [Android build instructions](docs/build-android.md). From `android`, run `./gradlew :app:assembleX86_64Debug :app:testX86_64DebugUnitTest :app:assembleX86_64DebugAndroidTest` for the emulator. Use a disposable test emulator for instrumentation. In the local Windows project layout, `python -I -B tests/check.py` checks the surrounding folders. Recreate the shortcut with `python -I -B tools/setup.py --shortcut` after installing the launcher. Android slots start the debug app in the dedicated headless emulator.

For a verified emulator build in that layout, run `python -I -B tools/install_android.py APK SHA256` with the tested file and its digest. The installer uses a shared start lock and prefers a free slot, then the oldest inactive Android copy. The initial project check stays available. If all slots are blocked, inspect `pending-android.json` and retry after the lock clears. The launcher checks the emulator name and APK digest. Android stores app data separately in the emulator.

### Testing connections

Add **Soundcore Sport X20** in **Demo Mode** and open **Dual Connections**. Connect Tablet in place of Laptop. Phone should remain connected. These peers are simulated. Test actual pairing, radio failures and audio on hardware separately.

With the debug app running, use `python -I -B tools/android_trace.py --serial SERIAL ../trace.csv` with an explicit ADB serial and a new file. Specify `--port` for a dedicated server. Capture before restarting the app. Each row gives the attempt number, event and elapsed milliseconds from that attempt. BROWSE starts at a committed horizontal swipe. HEADER_DRAWN and CONTROLS_DRAWN measure the first destination header and model dashboard draws from that swipe. Individual settings may arrive later. SOCKET_RETRY marks the single additional RFCOMM dial allowed when switching products. Each dial during a switch gets up to four seconds, with a 250 ms pause before the retry. This limit only applies to opening the socket. SETTINGS_SENT means the call returned. PEERS_UPDATED marks a changed view of the category, including its first load. Verify the resulting state on the device. The filtered CSV excludes names, addresses and payloads by design. Treat other logs as sensitive. Test the filter with `python -I -B tests/test_android_trace.py`.

## Upstream documentation

## About

OpenSCQ30 is free software for controlling settings for Soundcore headphones and earbuds. It was originally intended for the Soundcore Life Q30, after which the project was named, but a range of devices are now supported.

### Supported Platforms

[x] Windows - Ready  
[x] Linux - Ready  
[x] Android - Ready  
[ ] MacOS - Beta

### Supported Devices

If there's a device not in this list that you want to see supported, check if there's an issue for it, and give the issue for it a 👍 so that I can sort by reactions and prioritize. Otherwise, please open an issue to request support for the device.

| Model  | Name                         |
| ------ | ---------------------------- |
| A3004  | Soundcore Q20I               |
| A3005  | Soundcore Q11i               |
| A3027  | Soundcore Life Q35           |
| A3028  | Soundcore Q30 / Life Q30     |
| A3029  | Soundcore Life Tune          |
| A3030  | Soundcore Life Tune Pro      |
| A3031  | Soundcore Vortex             |
| A3033  | Soundcore Life 2 Neo         |
| A3035  | Soundcore Space One          |
| A3040  | Soundcore Space Q45          |
| A3062  | Soundcore Space One Pro      |
| A3116  | Soundcore Motion+            |
| A3330  | Soundcore C30i               |
| A3388  | Soundcore AeroClip           |
| A3876  | Soundcore V20i               |
| A3909  | Soundcore Liberty 2 Pro      |
| A3926  | Soundcore Life Dot 2S        |
| A3930  | Soundcore Liberty 2 Pro+     |
| A3931  | Soundcore Life Dot 2 NC      |
| A3933  | Soundcore Life Note 3        |
| A3935  | Soundcore Life A2 NC         |
| A3936  | Soundcore Space A40          |
| A3939  | Soundcore Life P3            |
| A3944  | Soundcore Life P2 Mini       |
| A3945  | Soundcore Life Note 3S       |
| A3947  | Soundcore Liberty 4 NC       |
| A3948  | Soundcore A20i               |
| A3949  | Soundcore P20i / P25i / R50i |
| A3951  | Soundcore Liberty Air 2 Pro  |
| A3952  | Soundcore Liberty 3 Pro      |
| A3953  | Soundcore Liberty 4          |
| A3954  | Soundcore Liberty 4 Pro      |
| A3955  | Soundcore P40i               |
| A3957  | Soundcore Liberty 5          |
| A3959  | Soundcore P30i / R50i NC     |
| A3968  | Soundcore Sport X20          |
| D1101  | Soundcore C50i               |
| D1202  | Soundcore P31i               |
| D1202C | Soundcore R60i NC            |
| D1301  | Soundcore Sleep A30          |
| D1402  | Soundcore Space 2            |

## Installing

See [GitHub Releases](https://github.com/Oppzippy/OpenSCQ30/releases). All files are signed with [my GPG key](https://kylescheuing.com/publickey.txt).

[![Flathub](https://img.shields.io/flathub/v/com.oppzippy.OpenSCQ30)](https://flathub.org/apps/com.oppzippy.OpenSCQ30)
[![IzzyOnDroid](https://img.shields.io/endpoint?url=https://apt.izzysoft.de/fdroid/api/v1/shield/com.oppzippy.openscq30)](https://apt.izzysoft.de/fdroid/index/apk/com.oppzippy.openscq30)

[![Packaging status](https://repology.org/badge/vertical-allrepos/openscq30.svg)](https://repology.org/project/openscq30/versions)

## Mirrors

Issues and pull requests are accepted on both GitHub and Codeberg, although CI and releases are only on github.

- GitHub: https://github.com/Oppzippy/OpenSCQ30
- Codeberg: https://codeberg.org/Oppzippy/OpenSCQ30

## Contributing

### Code

See [docs/development.md](docs/development.md)

### Translations

[![Translation status](https://translate.codeberg.org/widget/openscq30/multi-auto.svg)](https://translate.codeberg.org/engage/openscq30/)

## Demo

### Desktop

[desktop-demo.webm](https://github.com/user-attachments/assets/3df615f5-2e5d-44e8-9604-f5175c11ea5b)

### Android

[android-demo.webm](https://github.com/user-attachments/assets/bf48a9f3-db73-4f26-b1e7-edac5f3fba32)

## Building

- Windows: [docs/build-windows.md](docs/build-windows.md)
- MacOS: [docs/build-macos.md](docs/build-macos.md)
- Linux: [docs/build-linux.md](docs/build-linux.md)
- Android: [docs/build-android.md](docs/build-android.md)

## Running Tests

`just test` will run all unit and integration tests. To run tests for a specific package, use `just gui/ test` for example.

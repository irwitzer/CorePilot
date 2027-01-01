# OwlSwitch

OwlSwitch is an Android development fork of [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Kyle Scheuing and contributors. See the [license](LICENSE.txt) (GPL-3.0-or-later). The launcher uses OwlSwitch and retains the upstream package namespace. Upstream links, screenshots and downloads below describe OpenSCQ30.

### Android controls

OwlSwitch 2.20 updates the existing CorePilot installation in place. The Android package, tile component and notification channel IDs remain stable. Existing `.corepilot` backups can still be imported. New backups use `.owlswitch`.

Open **Mehr → Übersicht anpassen** while a device is selected to reorder or hide its cards. Use the arrows or drag a row. Stored layouts are included in app backups. **Schnellprofile** starts with every setting unchanged. Choose explicit values or load the current device state, review the preview and save. Only applying the preset sends those settings. Adjust media volume on Android or the product itself.

**Mehr → App-Einstellungen → OwlSwitch Lab** enables optional experiments. Multipoint Beta, manual A2DP codec selection and guided checks each have a separate switch. See the [A2DP observations and limits](docs/android-codecs.md). The regular tile and source notifications require a controllable source list. The notification offers up to three visible, disconnected destinations. Noise controls and the minimal service indicator have independent Android notification categories.

Long-press the OwlSwitch tile to open the app on systems that honor the tile preferences action. Under **Geräte**, choose **Geräteinfo** to inspect Bluetooth services even after setting up model controls. If a speaker stops responding while audio is connected, close its controls on the other phone or tablet, then choose **Steuerung erneut versuchen**. Leave Bluetooth pairing intact.

OwlSwitch 2.17 adds a read-only [capability check and developer guide](docs/adding-devices.md). Unknown audio devices get generic speaker, headphone or earbud artwork. A name match suggests a model and requires confirmation.

**Neutral** keeps the original EQ preset. **Flat** is separate. **Auf 0 dB** resets the editable bands, which may already be at zero.

The [Select 4 Go](docs/select-4-go.md) and [Motion Boom](docs/motion-boom.md) have dedicated drivers. For local playback takeover, connect both sources, select the speaker as the only Android media output and prepare a local player. Motion Boom does not report source names in the tested status response. The optional Windows helper is available in debug builds.

Choose **Mehr → Startansicht** to open **Übersicht** (default), **Klang** or **Geräte** on a fresh launch. The fixed tab order keeps **Mehr** on the right. Returning to an existing activity preserves its current view.

On **Keine Verbindung**, tap a saved device to reconnect or **Gerät hinzufügen** to review connected and paired audio devices. The most recently chosen physical device appears first. **Geräte** manages all entries. **Demo starten** runs a simulated Sport X20 with illustrative battery gauges. Choose **Mehr → Demo beenden** to return to the disconnected view. A fresh launch no longer starts a previous simulation automatically.

**Geräte → Hinzufügen** separates Android audio entries from verified control profiles. Choose **Speichern und prüfen** to check up to 32 service identifiers and seven standard fields. The check starts with an active audio link while the page is open. It can be cancelled or repeated. Cached services are marked. Play and pause require one matching media output on Android 13 or later. They affect the local media session. A service UUID alone does not establish support for headset controls.

Tap a disconnected source or drag the headset or active secondary source to it. Tap a connected source to disconnect without forgetting the bond. Hold a tile to sort, then drag onto the pen to edit or the bin to review removal. Disconnect before removal. In **Multipoint**, tap the active pin to release it, hide a tile with the eye, drag the label vertically or use **Reihenfolge** for arrows. Hidden sources still occupy slots. If neither source is pinned and playback history is unknown, select which connection should stay. **Neue Quelle koppeln** can free a slot on request and watch for a new connection. Activate pairing on the headphones.

**Mehr → App-Einstellungen** saves a versioned, unencrypted `.owlswitch` file via the system picker. Keep it private. Files contain device addresses, names, profiles and settings. Restore replaces local settings after validation and confirmation. Reopen the app and check Android pairing and permissions on a new phone. Weekly backups require a writable folder and run on activation, then on changes after seven days with the app open. Older files remain in the folder. Reset erases local app data and exits. External backups and Android Bluetooth bonds remain.

OwlSwitch checks the complete source list before changing a connection. With recovery enabled, it tries to restore the previous source if the slot remains vacant and allows one delayed retry. A new selection supersedes pending recovery. Headset sounds are independent. The dashboard also exposes the device’s power-off options when available.

Add the **OwlSwitch** tile in Android Quick Settings. Android 13 and later also offer a shortcut under **Mehr → App-Einstellungen**. The tile opens the source list of the sole eligible audio device. When several devices qualify, first choose the one to control. For a disconnected device use the app. On Android 17 and later OwlSwitch attempts a direct media connection for an eligible companion association. Other devices use Android Bluetooth settings. A pairing prompt requires an explicit tap.

**App-Einstellungen** offers independent Android categories for Multipoint switching, noise control and a minimal service notification. All three are optional by default. Android requires the service notification in background mode. Quick actions require an active session and the corresponding controls. Up to three inactive, visible sources appear in saved order. If both slots are occupied and neither source is pinned, choose which one to keep. Tap a source label in the Multipoint list to toggle its connection. You can disable the warning before disconnecting the last source.

**Mehr** switches German and English, light and dark mode, accent and the halo or wave backdrop. Use **Klang** for the equalizer and 3D sound. A quick preset only applies the settings you chose in its editor. Hidden legacy transfer tools remain in the codebase.

OwlSwitch checks Android media links separately from device controls. Automatic controls are enabled by default for saved audio devices when the app is open. See [Bluetooth test cases](docs/bluetooth-tests.md) for the physical verification plan.

### Interactive interface prototype

Open [interface/index.html](interface/index.html) locally in a modern browser. Drag the headphones or the active source onto a destination, or select it directly. The pinned source stays connected. Use the desktop controls or **Mehr → Verbindung simulieren** to try a slow response or the next connection failing. **Mehr → Ersteinrichtung testen** opens the simulated permission flow. Reload to reset simulated state. The browser remembers **Mehr → Startansicht** when local storage is available. **Demo zurücksetzen** clears this preference too.

The German prototype uses sample data and an illustrative product rendering. It never requests Bluetooth or changes system audio. The X20 curves come from the Rust module. The other models illustrate the navigation and do not claim hardware parity. To make a self-contained copy, run `python -I -B tools/package_interface.py ../OwlSwitch.html` with a new output path.

With Chrome and the Playwright package available to Node, run `node tests/interface.cjs` to exercise the prototype. Pass a standalone HTML path as an optional argument to test the packaged copy.

### Android development

Follow the [Android build instructions](docs/build-android.md). From `android`, run `./gradlew :app:assembleX86_64Debug :app:testX86_64DebugUnitTest :app:assembleX86_64DebugAndroidTest` for the emulator. Use a disposable test emulator for instrumentation. In the local Windows project layout, `python -I -B tests/check.py` checks the surrounding folders. Recreate the shortcut with `python -I -B tools/setup.py --shortcut` after installing the launcher. Android slots start the debug app in the dedicated headless emulator.

For a verified emulator build in that layout, run `python -I -B tools/install_android.py APK SHA256` with the tested file and its digest. The installer uses a shared start lock and prefers a free slot, then the oldest inactive Android copy. The initial project check stays available. If all slots are blocked, inspect `pending-android.json` and retry after the lock clears. The launcher checks the emulator name and APK digest. Android stores app data separately in the emulator.

### Testing connections

Add **Soundcore Sport X20** in **Demo Mode** and open **Dual Connections**. Connect Tablet in place of Laptop. Phone should remain connected. These peers are simulated. Test actual pairing, radio failures and audio on hardware separately.

With the debug app running, use `python -I -B tools/android_trace.py --serial SERIAL ../trace.csv` with an explicit ADB serial and a new file. Specify `--port` for a dedicated server. Capture before restarting the app. Each row gives the attempt number, event and elapsed milliseconds from that attempt. SETTINGS_SENT means the call returned. PEERS_UPDATED marks a changed view of the category, including its first load. Verify the resulting state on the device. The filtered CSV excludes names, addresses and payloads by design. Treat other logs as sensitive. Test the filter with `python -I -B tests/test_android_trace.py`.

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

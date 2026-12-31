# CorePilot

CorePilot is an Android development fork of [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Kyle Scheuing and contributors. See the [license](LICENSE.txt) (GPL-3.0-or-later). The launcher uses CorePilot and retains the upstream package namespace. Upstream links, screenshots and downloads below describe OpenSCQ30.

### Android controls

Choose **Mehr → Startansicht** to open **Übersicht** (default), **Klang** or **Geräte** on a fresh launch. The fixed tab order keeps **Mehr** on the right. Returning to an existing activity preserves its current view.

On **Keine Verbindung**, tap a saved device to reconnect or **Gerät hinzufügen** to open the model picker. The most recently chosen physical device appears first. **Geräte** manages all entries. **Demo starten** runs a simulated Sport X20 with illustrative battery gauges. Choose **Mehr → Demo beenden** to return to the disconnected view. A fresh launch no longer starts a previous simulation automatically.

After granting Bluetooth access in **Geräte**, look for an Android A2DP connection or choose a model manually. A name match is only a suggestion. The pairing list highlights connected devices.

Tap a destination or drag the headset or active secondary source to it. Select the pin in **Multipoint** to protect a connected source, or hold its tile. Hold an inactive tile to edit the name and icon. The dashboard keeps the pinned tile visible and scrolls the remaining sources horizontally after the fourth tile. Names, icons, pin and order are local to this installation.

CorePilot waits for a vacant slot before connecting. On failure it tries the previous source once if the slot is still free and recovery is enabled. A failed target remains marked until dismissed, superseded or a new switch succeeds. Choose **Multipoint → Sortieren** to arrange the other sources. Configure recovery and the optional error cue in the same sheet. Headset sounds are independent. Retrying an unsuccessful switch can restore the previous source if the slot remains vacant.

**Mehr** switches German and English, light and dark mode, accent and the halo or wave backdrop. Use **Klang** for the equalizer and 3D sound. **Schnellprofile** stores a snapshot. Select which values to apply before activating a preset. Hidden legacy transfer tools remain in the codebase.

CorePilot checks Android media links separately from device controls. Automatic controls are enabled by default for saved audio devices when the app is open. See [Bluetooth test cases](docs/bluetooth-tests.md) for the physical verification plan.

### Interactive interface prototype

Open [interface/index.html](interface/index.html) locally in a modern browser. Drag the headphones or the active source onto a destination, or select it directly. The pinned source stays connected. Use the desktop controls or **Mehr → Verbindung simulieren** to try a slow response or the next connection failing. **Mehr → Ersteinrichtung testen** opens the simulated permission flow. Reload to reset simulated state. The browser remembers **Mehr → Startansicht** when local storage is available. **Demo zurücksetzen** clears this preference too.

The German prototype uses sample data and an illustrative product rendering. It never requests Bluetooth or changes system audio. The X20 curves come from the Rust module. The other models illustrate the navigation and do not claim hardware parity. To make a self-contained copy, run `python -I -B tools/package_interface.py ../CorePilot.html` with a new output path.

With Chrome and the Playwright package available to Node, run `node tests/interface.cjs` to exercise the prototype. Pass a standalone HTML path as an optional argument to test the packaged copy.

### Android development

Follow the [Android build instructions](docs/build-android.md). From `android`, run `./gradlew :app:assembleX86_64Debug :app:testX86_64DebugUnitTest :app:assembleX86_64DebugAndroidTest` for the emulator. Use a disposable test emulator for instrumentation. In the local Windows project layout, `python -I -B tests/check.py` checks the surrounding folders. Recreate the shortcut with `python -I -B tools/setup.py --shortcut` after installing the launcher. Android slots start the debug app in the dedicated headless emulator.

For a verified emulator build in that layout, run `python -I -B tools/install_android.py APK SHA256` with the tested file and its digest. The installer uses a shared start lock and prefers a free slot, then the oldest inactive Android copy. The initial project check stays available. If all slots are blocked, inspect `pending-android.json` and retry after the lock clears. The launcher checks the emulator name and APK digest. Android stores app data separately in the emulator.

### Testing connections

Add **Soundcore Sport X20** in **Demo Mode** and open **Dual Connections**. Disconnect Tablet and connect Computer. Phone should remain connected. These peers are simulated. Test actual pairing, radio failures and audio on hardware separately.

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

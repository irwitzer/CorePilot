# OwlSwitch · Beta

OwlSwitch is an open-source Android app for managing Bluetooth headphones and speakers. On a compatible Multipoint headset, you can keep your phone connected and switch the second connection from your laptop to your tablet directly from Android’s Quick Settings.

Each device has its own dashboard. Choose which controls appear, arrange them in the order you use them and save presets for noise cancellation, EQ and other settings your device supports.

**Android 17 or later is recommended** for the widest range of Bluetooth controls, including direct connections to paired devices. OwlSwitch runs on Android 8.0 and later. I’ve tested selected features on older devices. Available controls also depend on your phone and audio device.

**Languages** · English and German. OwlSwitch starts in German if your device is set to German and in English otherwise.

OwlSwitch is an ongoing beta. It deliberately offers a subset of the features in [Kyle Scheuing’s OpenSCQ30 app](https://github.com/Oppzippy/OpenSCQ30). If you need a control that’s missing here, check OpenSCQ30 for your model.

## Getting started

1. [Build and install OwlSwitch](docs/build-android.md). You can explore the built-in demo without any audio hardware. It hides when you add your first real device. You can show it again in **More → App settings**.
2. Pair your device in Android, then select it under **Devices → Add device**.
3. Swipe across the **Controls** header to browse devices. Tap the speaker to change Android’s media output.

Swipe the product in **Sound** or **More** to browse the same connected devices in the same order as **Controls**. A media connection or a held control session qualifies. The device section disappears when nothing is selected. The disconnected start screen offers up to six saved devices, prioritizing recently observed connections.

- **Sound** changes the selected device. Noise control comes first, followed by switches such as BassUp or 3D sound, presets and the equalizer. Only available controls appear. Use **Take control** to reconnect a released session. With a basic device such as ACTON, the page explains why sound controls are unavailable.
- Select a preset to apply it. **Show all presets** expands long lists. Drag a band to edit the curve. If the bands extend beyond the screen, swipe across their labels. Save your curve and select it to rename or delete it. The BOOM 2 offers four presets in **Sound**, even when its shortcut is hidden in **Controls**.
- Under **Devices**, remote power appears beside the device name for supported models. The controls and Bluetooth buttons stay on the lower row.
- Use **More → Edit control cards** to drag cards by their handles or hide them with the eye button. Changes apply immediately to this device. Hiding an alarm card leaves its alarm active.
- **More → App settings** contains the start screen, language, demo, connection preferences and notifications. **Appearance** previews the selected device, background and accent.
- **More → App settings → OwlSwitch Lab** includes **Quick presets**. Turn it on to show the card in **Controls** and the editor in **More**. Turning it off keeps your saved presets. Sound presets and EQ remain available independently.
- **More → Source devices** manages names, icons, visibility and order across compatible products on this phone or tablet. The list is available offline. Each product keeps its own pairings.
- **Automation & sounds** includes the power-off timer and device tones where supported.

Tap the **i** in **Controls**. Drag the sheet up or tap **Battery & details** to see the charge levels your device reports. On a media connection, tap **Details** beside the Bluetooth codec to inspect it. When codec switching is available, the button reads **Change**.

For Sport X20, open **Battery & details → Find device**. Remove both earbuds and keep them away from ears. Tap **Left** or **Right** once to start a loud search tone. Tap **Stop** and wait for silence before putting either earbud back in. Leaving the screen or pausing the app also requests a stop. A lost connection or terminated app may prevent it. Keep the earbuds out until they are silent, even if the screen has closed.

In **Devices** and **Controls**, the chain manages this Android device’s Bluetooth connection. On compatible devices, the cross beside it releases or takes the control session without changing media output. Teal means OwlSwitch has control. On supported models, release control on one device before taking it on another. Automatic reconnection skips a released device while the app process stays alive.

On new installations, auto-connect and background connections are enabled. Android controls whether the persistent notification is visible. Connecting after a restart is optional.

OwlSwitch can keep several devices under control while you move between dashboards. Android sets a separate limit for simultaneous audio links. In **App settings → Release controls automatically**, choose Never (default), on leaving the app, or 2, 5, 15, 30 or 60 minutes of inactivity. This preference applies to this installation. Each device has its own timer.

For a UE BOOM 2 with Bluetooth standby, tap the power button in **Devices** to wake the speaker or put it in standby. See [remote power](docs/ue-boom-2.md#using-the-controls) for the status indicators.

On Android 17 and later, tap a disconnected chain to request a Bluetooth connection. If needed, approve the selected device for OwlSwitch in Android first. This also works for paired devices without a Soundcore driver. The app checks for a media profile on that device. If a direct request fails, you can choose to open Bluetooth settings. Hold the chain to go there directly. On older Android versions, select the paired device in Bluetooth settings to connect.

Direct disconnection also requires Android 17 and a companion association. When unavailable, OwlSwitch can ask a supported Multipoint headset to disconnect a uniquely identified local source. Otherwise it opens Bluetooth settings. Pairing is preserved. The separate speaker action in **Device info** can disconnect other hosts too.

The two optional notifications show the current noise mode and connected visible sources in the group summary. Open the group for **ANC** and **Multipoint** controls. A teal icon and check indicate each active choice. Expand an individual notification for larger controls.

Both rows control the same headset, independently of the dashboard. With multiple eligible control sessions, the current media output takes priority. If the output is unavailable or ambiguous, the previous eligible headset stays selected, then the most recently used one. A single eligible headset needs no audio route. Only enabled, usable rows appear. When control is released, actions from that session expire.

The Multipoint tile opens the headset currently playing media when Android identifies it. Use **Back** to select another headset without rerouting audio. Connected sources are highlighted. Tap a broken chain to connect a paired source or the chain beside an unpinned source to disconnect it. A pin on the device icon marks the source to keep.

Under **More → App settings → Audio output dialog**, choose **OwlOut** (default on new installations) or Android for the speaker button. In Quick Settings, **OwlSwitch** opens Multipoint and **OwlOut** opens the output picker. OwlOut lights up when an external media output is available, even while the phone or tablet is playing through its own speakers. On Android 11 and later, OwlSwitch checks the system routes exposed by the device. It requests Nearby devices access when needed for Bluetooth route discovery. If destinations cannot be identified and selected directly, Android’s chooser or Bluetooth settings open immediately. The picker verifies a transfer against the system controller. A failed transfer stays in the picker.

A source marked **Not reported here** is saved in the app but missing from this headset’s current list. An **Unknown source** shows the last two address bytes until a name becomes available. Removing it from the list keeps the hardware pairing. Use **Restore** under **Source devices** to show it again.

Under **More → Backup & restore**, you can back up locally and [use Google Drive](docs/build-android.md#optional-google-drive-backups) independently. Choose **Link a Drive file** to create a copy you can update in one tap. Each destination has its own weekly switch. Keep your optional backup password somewhere safe. The restore preview shows which devices are already paired on this Android device.

## Supported devices

OwlSwitch uses drivers from the [OpenSCQ30 device list](https://github.com/Oppzippy/OpenSCQ30#supported-devices). See the [local driver inventory](docs/drivers.md) for aliases and modules. Speaker controls include [Soundcore Motion Boom](docs/motion-boom.md), [Soundcore Select 4 Go](docs/select-4-go.md) and [UE BOOM 2](docs/ue-boom-2.md).

**Please send Soundcore device requests, protocol findings and driver contributions directly to [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30/issues).** I don’t accept pull requests here for devices I can’t test myself.

<details>
<summary>View the OwlSwitch device list</summary>

<!-- devices:start -->

| ID     | Device                       | Support  |
| ------ | ---------------------------- | -------- |
| A3004  | Soundcore Q20I               |          |
| A3005  | Soundcore Q11i               |          |
| A3027  | Soundcore Life Q35           |          |
| A3028  | Soundcore Q30 / Life Q30     |          |
| A3029  | Soundcore Life Tune          |          |
| A3030  | Soundcore Life Tune Pro      |          |
| A3031  | Soundcore Vortex             |          |
| A3033  | Soundcore Life 2 Neo         |          |
| A3035  | Soundcore Space One          |          |
| A3040  | Soundcore Space Q45          |          |
| A3062  | Soundcore Space One Pro      |          |
| A3116  | Soundcore Motion+            |          |
| A3118  | Soundcore Motion Boom        | Extended |
| A31B1  | Soundcore Select 4 Go        | Extended |
| A3330  | Soundcore C30i               |          |
| A3388  | Soundcore AeroClip           |          |
| A3876  | Soundcore V20i               |          |
| A3909  | Soundcore Liberty 2 Pro      |          |
| A3926  | Soundcore Life Dot 2S        |          |
| A3930  | Soundcore Liberty 2 Pro+     |          |
| A3931  | Soundcore Life Dot 2 NC      |          |
| A3933  | Soundcore Life Note 3        |          |
| A3935  | Soundcore Life A2 NC         |          |
| A3936  | Soundcore Space A40          |          |
| A3939  | Soundcore Life P3            |          |
| A3944  | Soundcore Life P2 Mini       |          |
| A3945  | Soundcore Life Note 3S       |          |
| A3947  | Soundcore Liberty 4 NC       |          |
| A3948  | Soundcore A20i               |          |
| A3949  | Soundcore P20i / P25i / R50i |          |
| A3951  | Soundcore Liberty Air 2 Pro  |          |
| A3952  | Soundcore Liberty 3 Pro      |          |
| A3953  | Soundcore Liberty 4          |          |
| A3954  | Soundcore Liberty 4 Pro      |          |
| A3955  | Soundcore P40i               |          |
| A3957  | Soundcore Liberty 5          |          |
| A3959  | Soundcore P30i / R50i NC     |          |
| A3968  | Soundcore Sport X20          | Extended |
| D1101  | Soundcore C50i               |          |
| D1202  | Soundcore P31i               |          |
| D1202C | Soundcore R60i NC            |          |
| D1301  | Soundcore Sleep A30          |          |
| D1402  | Soundcore Space 2            |          |
| —      | ACTON BLUETOOTH              | Basic    |
| —      | Philips TAT1209              | Basic    |

<!-- devices:end -->

A blank support level means the driver is available but has not been verified in [hardware tests](docs/bluetooth-tests.md#hardware-evidence-behind-the-device-list). The IDs are driver keys. The Select 4 Go retail model number may differ from A31B1. Motion Boom and Select 4 Go both support playback controls. Neither returned a selectable list of remote sources during testing.

</details>

## OwlSwitch bugs and development

I develop OwlSwitch as a personal learning project. [App bug reports](https://github.com/irwitzer/OwlSwitch/issues/new/choose) are welcome. Please include the app version, Android version and steps to reproduce the problem. I can’t guarantee a fix or a timeline.

[Build and tests](docs/build-android.md) · [Device detection](docs/adding-devices.md) · [Bluetooth checks](docs/bluetooth-tests.md) · [Codecs](docs/android-codecs.md) · [Changelog](CHANGELOG.md)

## Credits

Thanks to Kyle Scheuing and the [OpenSCQ30 contributors](https://github.com/Oppzippy/OpenSCQ30/graphs/contributors) for the Bluetooth protocol research and device drivers behind OwlSwitch. To support that work, [sponsor Kyle directly](https://github.com/sponsors/Oppzippy).

[GNU GPL v3 or later](LICENSE.txt)

# OwlSwitch

OwlSwitch is an open-source Android app for Bluetooth headphones and speakers. Switch between a phone and a laptop on a Multipoint headset, adjust noise cancellation or save an EQ preset for each device. Available controls depend on the model and firmware.

## Getting started

1. [Build and install OwlSwitch](docs/build-android.md). To explore without audio hardware, start the demo.
2. Pair your headphones or speaker in Android. In OwlSwitch, open **Devices → Add device** and select the paired product.
3. Swipe across the **Controls** header to browse devices. Tap the speaker to change Android’s media output. Use **Multipoint** to switch the sources connected to the headset itself.

Under **More**, customize each dashboard and set up optional backups. Google Drive currently uses Android’s file picker. Keep backup files private.

## Supported devices

- **Basic** — Android connection status and standard Bluetooth service checks.
- **Extended** — Tested device controls such as EQ and timers.
- **Full** — Device controls plus verified Multipoint source selection.

Ratings reflect [hardware tests](docs/bluetooth-tests.md#hardware-evidence-behind-the-device-list). A blank cell means the driver is available but its support level is unverified.

<details>
<summary>Show the device list</summary>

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
| A3968  | Soundcore Sport X20          | Full     |
| D1101  | Soundcore C50i               |          |
| D1202  | Soundcore P31i               |          |
| D1202C | Soundcore R60i NC            |          |
| D1301  | Soundcore Sleep A30          |          |
| D1402  | Soundcore Space 2            |          |
| —      | ACTON BLUETOOTH              | Basic    |
| —      | Philips TAT1209              | Basic    |

<!-- devices:end -->

The IDs are driver keys. Select 4 Go uses A31B1 internally. The retail model number can differ. On [Motion Boom](docs/motion-boom.md) and [Select 4 Go](docs/select-4-go.md), you can control playback. Neither speaker reported a list of remote sources during testing.

</details>

## Development and support

- [Android build and tests](docs/build-android.md) · [Device detection](docs/adding-devices.md) · [Bluetooth checks](docs/bluetooth-tests.md) · [Codecs](docs/android-codecs.md) · [Changelog](CHANGELOG.md)
- [Report an OwlSwitch bug](https://github.com/irwitzer/OwlSwitch/issues/new/choose). This is a personal project. Fixes depend on available time and test hardware.
- Send new Soundcore device requests and protocol findings to [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30/issues). OwlSwitch accepts device changes only for hardware the maintainer can test or drivers already accepted upstream.

OwlSwitch builds on [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Kyle Scheuing and contributors. Their work on Bluetooth protocols and device drivers makes these controls possible. [Sponsor the upstream maintainer](https://github.com/sponsors/Oppzippy).

[GNU GPL v3 or later](LICENSE.txt)

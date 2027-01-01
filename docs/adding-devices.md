# Adding audio devices to OwlSwitch

Send Soundcore device requests and driver contributions to [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30/issues). See [support guidelines](request-soundcore-device.md) for details. The [driver notes](development.md) cover packet layouts inherited from OpenSCQ30.

## Start with the basic check

Pair the audio device in Android, open **Devices → Add device** and select **Save and check**. Use this path to explore a product without a model-specific driver. The app checks only the selected bonded address. When offline, the panel can display cached UUIDs and waits for an audio connection while the page is open.

The check has a 70 second deadline. It refreshes classic services through [Android SDP](<https://developer.android.com/reference/android/bluetooth/BluetoothDevice#fetchUuidsWithSdp()>) and, on LE or dual-mode devices, uses a dedicated [GATT client](https://developer.android.com/reference/android/bluetooth/BluetoothGatt). It does not scan for nearby devices, write characteristics or try vendor commands. Cancellation closes the app's client. Android may finish a previously submitted SDP query independently.

- `Capabilities.kt` matches 32 full service identifiers from the [Bluetooth SIG Assigned Numbers](https://www.bluetooth.com/specifications/assigned-numbers/). Several describe different roles of the same profile. Private identifiers remain visible in Details.
- `CapabilityScan.kt` reads only advertised, readable characteristics with matching service and characteristic UUIDs. The seven enabled field types are manufacturer, model, firmware, hardware, software, PnP ID and battery. The scanner skips the volume characteristic. A read timeout ends that session to avoid misattributing a late reply.
- `AudioCache.kt` persists service IDs and a timestamp per device. It also tracks pending checks. Read values stay in memory. Treat all service identifiers and device addresses as potentially identifying when sharing screenshots.
- `AudioLinks.kt` includes calls-only headsets for discovery. Local media commands additionally check the selected media output. A service list cannot establish absolute volume, simultaneous connections, source switching or a safe vendor command set.

## Inspect a device without changing settings

While the standard check is running, each published result updates the provisional explanation. After five seconds without new evidence the user can retain the partial result. The Android UI ignores late callbacks once the owner has stopped or the check has been cancelled. Only current service evidence can authorize a matching endpoint. A timestamped cache entry or alias is a hint.

- `StandardProfiles.kt` compares the complete live SDP set against local ACTON BLUETOOTH and Philips TAT1209 observations. Service roles explain media reception, media control or hands-free support. A serial service alone says nothing about its protocol. Conflicting model information and extra services prevent a reference match. Both devices retain basic controls.
- `lib/src/inspection.rs` evaluates model identifiers, service records, cache conflicts, driver ownership and firmware rules. `android/src/inspection.rs` exposes the findings without raw packets. The app does not import command lists from external projects.
- With **OwlSwitch Lab → Investigate device** enabled, expand **Profile** under device information. The selected live driver can perform one confirmed read. Motion Boom 00.55 uses 01 06 and Select 4 Go 4.3.6 uses 01 01. Sport X20 reads sources only with dual mode already enabled. No second control session is acquired. Unknown variants stay on their regular control or basic view.
- The guided playback task records seven Android playback states, including quiet controls. The app starts no media. A second matching trial after an observed reconnection strengthens the local observation. When there is no source list, the user can report a simultaneous media connection on a second device. Neither outcome enables vendor writes.
- Report preview includes the phase and revision. The user can include standard service labels, field names and an allowlisted decision. It excludes names, addresses, private identifiers, characteristic values, peer lists and raw frames. This report is separate from the private settings backup.

### Independent protocol examples

Two test-only parsers in `lib/src/inspection/jbl.rs` check a possible ambiguity before adding another manufacturer. The framing examples are derived from the format descriptions and reference tests of [JBLControl, MIT](https://github.com/ffrafat/JBLControl/tree/1f62789b8009b503b427b15ae42987208c0e9359) and [ha-jbl-partybox, MIT](https://github.com/pauci/ha-jbl-partybox/tree/9fbfdd0b15dfea6ea8cc98eb70d5b0f4399d741c). The new test data uses synthetic battery values and excludes identifiers. Both variants use reply 0x12. The Flip 7 example uses one fixed-width token per frame, the PartyBox Stage 320 example uses length-delimited fields. The tests reject wrong product and firmware variants, duplicate data, partial frames, invalid charge and cross-decoding. Neither parser ships in the app. Local hardware validation is outstanding.

## Add a verified Soundcore model

1. Check for an existing driver in [the registry](../lib/src/devices/device_model.rs). Share a driver only when captures confirm matching payloads and responses. Real and demo connections use the same dispatch table. Append enum variants to keep existing demo addresses stable.
2. Run the following preview from the repository root. Replace the example code and label. Remove `--dry-run` to create the files on a development branch. Choose `earbuds`, `headphones` or `speaker` for fallback art.

    ```sh
    python -I -B lib/scripts/new-soundcore-device.py A9999 "Example speaker" --artwork speaker --dry-run
    ```

3. The generator updates the module list, enum, dispatch table, English label and Android artwork. Its packet parser assumes a serial number placeholder. **Replace it before connecting hardware.** For nine-band speakers compare [Motion Boom](motion-boom.md) and [Select 4 Go](select-4-go.md). Their common behavior lives in `lib/src/devices/soundcore/common/modules/speaker.rs`. Keep packet offsets, limits and command IDs in the model driver.
4. Verify status first. Record firmware, lengths, checksum and unsolicited events. Change one reversible setting at a time and confirm it with an independent read. Never retry a toggle as a status request. Use synthetic fixtures with identifiers removed. Test truncated packets, invalid ranges, partial writes and demo behavior. Document anything untested.
5. Provide an original or cleared product image and its provenance before replacing generic artwork. Avoid committing captures, debug keys, backups and local build artifacts.
6. Run `python -I -B scripts/generate-readme` from the repository root to refresh the [device list](../README.md#supported-devices). New drivers start with a blank rating. Document the tested hardware and verified controls in [Bluetooth checks](bluetooth-tests.md) before assigning a rating.

## Generic Android artwork

The three fallback illustrations were generated for OwlSwitch with OpenAI image generation and converted to transparent WebP. They represent device categories. No brand or model identification is implied. Keep product-specific artwork separate and document its origin when adding a model.

| Resource                                                                                      | Bytes | SHA-256                                                            |
| --------------------------------------------------------------------------------------------- | ----: | ------------------------------------------------------------------ |
| [generic_earbuds.webp](../android/app/src/main/res/drawable-nodpi/generic_earbuds.webp)       | 31132 | `b9b2dd268ac8cf9686f474bc90720a0a387dc3e93643e6adc5cac9ef79e64eb4` |
| [generic_headphones.webp](../android/app/src/main/res/drawable-nodpi/generic_headphones.webp) | 46456 | `bb466df27edc99a95d44559e76697e5ee696f6a4c5c4034809ed17466e5477ff` |
| [generic_speaker.webp](../android/app/src/main/res/drawable-nodpi/generic_speaker.webp)       | 55726 | `1312b0d2ff1901d7833e53b018b3f6990120e5e3e2d1640b3c28e6743f8dd8fe` |

## Checks for a standalone checkout

```sh
python -I -B -m unittest discover -s tests
cargo test --locked -p openscq30-lib --lib
cd android
./gradlew :app:testX86_64DebugUnitTest :app:assembleX86_64Debug :app:assembleX86_64DebugAndroidTest :app:assembleArm64-v8aDebug
```

The Python catalog test checks driver identifiers, labels, artwork and the published list. Rust exercises the demo registry. Run instrumentation on a disposable Android emulator, then repeat the [physical checks](bluetooth-tests.md). The surrounding Windows workspace check in `tests/check.py` is separate.

## Comparing manufacturer controls

Before adding a new command, exercise the matching feature in the manufacturer app on the target firmware. Record the initial media links, the controlling app and the exact action. Compare a free session, a competing app on the same host and a competing app on another host. Confirm control with a device response or a reversible setting, restore the previous value and verify the media links separately. Keep raw captures and device identifiers private. Record negative results and distinguish an open transport from a working control session.

# Bluetooth checks for OwlSwitch

## Regression checklist

Use the [debug build](build-android.md) on test devices you control. Record the app version, firmware, Android version and starting connections. Verify media output, call audio and model controls separately. A working control session alone cannot prove where music plays.

| Scenario                 | What to verify                                                                                                                                                                                                       |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Two connected products   | Swipe across the expanded and compact header. The selected device changes while playback stays on its route. The speaker icon opens the Android picker or its system fallback.                                       |
| Calls only               | Open the device even without media audio. Its status must distinguish calls from media. An unconfirmed output must never get a check mark.                                                                           |
| Disconnect and reconnect | Use the link icon in Controls and Devices. Only the selected product should disconnect. Its Android pairing remains. Check the pending indicator, cancellation, timeout and return from Android settings.            |
| Two identical headsets   | Change names, dashboard order, presets and EQ on one unit. Confirm the other keeps its own values after switching and restarting.                                                                                    |
| Sport X20                | Read the list with one and two sources. Switch with and without a pin. Check the result on the headset, including hidden sources. Verify noise modes, EQ and button assignments.                                     |
| Unreachable target       | Test optional recovery with a target that is off. Start a second attempt. A stale error or delayed recovery must never overwrite a newer choice.                                                                     |
| Quick access             | Compare the tile and notification against the saved source order. The notification skips the identified local source. Selecting a source must keep its position stable.                                              |
| Speakers                 | Check EQ, prompts and timers against a fresh status read. Test [Motion Boom](motion-boom.md) and [Select 4 Go](select-4-go.md) separately. Keep manual playback handover distinct from a list of selectable sources. |
| Other products           | Run the [basic check](adding-devices.md). Test missing permission, cancellation, timeout and cached results. A service match alone must never trigger vendor commands.                                               |
| Codec                    | Compare the active value with Android. If switching is available in Lab, select an alternative and check both confirmation and later fallback. See [measurements](android-codecs.md).                                |
| Upgrade and restore      | Update with the same key. Verify names, source order, presets and preferences. Use an isolated profile for restore and reset. Verify the preview skips unpaired devices.                                             |

## Hardware evidence behind the device list

- **Extended · Sport X20 (A3968).** A unit with firmware 01.65 reported five saved sources and two connected sources. In a separate series with an Android 14 tablet pinned, all 30 routine switches confirmed the target pair. Median time was 2.62 seconds with a range of 1.59–6.15 seconds. The measurement ended at source confirmation. Audio was not checked on every run. An unavailable target and a late connection were observed separately.
- **Extended · Motion Boom (A3118, 00.55) and Select 4 Go (A31B1, 4.3.6).** Both returned model-specific settings. Neither returned an addressable source list in the recorded trials. A second controller can fail to obtain status even when audio is connected.
- **Basic · ACTON BLUETOOTH and Philips TAT1209.** Both advertised audio reception and remote control. The Philips also advertised hands-free and serial services. These observations support the Android service check only.

A rating covers the tested functions and firmware. Other drivers remain unrated until a hardware result is available.

## Device actions

- **Sport X20 (A3968), firmware 01.65.** Earlier OwlSwitch hardware tests verified write `10 89` with `01 00 00` (left), `00 01 00` (right) and `00 00 00` (stop). The acknowledgement was empty. Read `10 09` without payload to obtain the three flags in left, right, case order. Both active states and the subsequent all-zero state were observed. The tablet also verified a short left pulse. Status alone cannot establish acoustic continuity.
- **OwlSwitch session.** The previous one-second stop and 350 ms restart gap were both app-controlled. Require idle, start once, then check the selected side after 250 ms. Wait for Stop, pause, disposal, device change or link loss without periodic writes or polling. Stop also interrupts activation checks. After an uncertain start, attempt cleanup. Check idle 100 ms after each stop, with at most three stop attempts. No case command, simultaneous start or automatic resume.
- **Verification boundary.** Simulated RFCOMM tests cover over a minute of uninterrupted ownership, cancelled and failed starts, off-state verification, link loss and cancellation. The UI tests inject silent callbacks. A previous Soundcore connection trace contained an idle `10 09` report. It did not capture an active search. The vendor start/stop sequence, any keep-alive, firmware timeout and behaviour after link loss or process death remain unverified. A lost connection can prevent both stop and verification.
- **Pending listening test.** Obtain explicit permission, remove both earbuds and keep them away from people and animals. Have a way to silence them immediately. Check a short manual stop first. For each app and side separately, record a timestamped trace for at least ten seconds, compare continuity by ear, check the opposite side and verify manual stop and leaving the page. Never assume a disconnected or unresponsive earbud is silent.
- **Disconnect on Android 14.** With an X20 connected to both tablet and phone, tapping the header chain on the tablet removed the tablet from the active connections. The phone remained connected and Android retained the bond. The fallback uses the current device session and the unedited Bluetooth name. The existing driver validates the connection snapshot before sending `0B 81`. It never uses the forget command. Check duplicate and missing names, which must offer Android settings instead.
- **Speaker pairing investigation.** Both speakers answered their model-specific status request. Neither supplied a source list in response to `0B 01`. Select 4 Go returned `00` for `0B 85` and Motion Boom gave no matching response. Neither appeared during the test scan on a third phone. This is inconclusive, especially with both multipoint slots in use. No speaker pairing or stereo command is exposed.

## Collecting evidence

For a debug build, run `python -I -B tools/android_trace.py --serial SERIAL ../trace.csv` with a new private output path before restarting the app. Use `--port` for a dedicated ADB server. Compare `BROWSE`, `HEADER_DRAWN` and `CONTROLS_DRAWN` for view changes. Confirm connection results independently.

For protocol analysis, use the [capture notes](capture-bluetooth-logs.md) and [Lua dissector](../tools/wireshark/plugins/soundcore.lua). In Wireshark, filter on `soundcore`. Use `soundcore.command == 0x0b01` for source queries on compatible models. The speaker-specific decoders are opt-in. Keep captures and identifying fields private.

To check the installed dissector without hardware, run `python -I -B tools/wireshark/check.py /path/to/tshark`. This uses 39 synthetic packets and checks both checksum modes.

## Device cards and source shortcuts in 3.4.7

- Tap the body of a disconnected card and compare it with tapping the chain. Both start the same connection attempt with inline progress. Once connected, tapping the card opens controls. Only the chain can disconnect the Bluetooth link.
- Enter Controls and tap the same tab again within one second. While already in Controls, use the system double-tap interval. On Android 13 and later, verify that a uniquely identified Bluetooth media output opens its controls without changing playback. Local and ambiguous routes must leave the selected device unchanged.
- With a multipoint headset linked, select phone audio or control a different speaker. Reopen Quick Settings. Check that the OwlSwitch tile still indicates availability. The current session supplies live capability information. Other connected models use their last known capability until opened.
- Test the source list with a pinned host and another connected source. Only the second chain should disconnect. Change the pin before confirming a last-source warning and check that stale actions cannot disconnect the new host. Verify that disconnected sources can still be connected.

## Retrying device controls (3.4.10)

On a linked device, release controls and request them again. While waiting, the product image, status, battery area and action row should stay in place. The progress ring surrounds the control button. A rejected request briefly colors that button and allows another attempt. The Bluetooth button and both retry entry points must ignore repeated input while the request is pending. Exercise immediate failure, two failures in succession, rotation, loss of a running control session with media still connected and eventual success. Compare with the emulator test in ControlsHeaderTest. Validate real controller contention separately.

## Device names and local media output (3.4.11)

- Open Display name on both a basic Bluetooth device and a driver-backed device. Check that Save changes only the OwlSwitch label. Use Android name should remove the local override. Rename in Android should request access for the selected device only if required. Cancel the request and verify the previous label survives. Grant access and verify the new name in Android and OwlSwitch. If the platform cannot rename, check the Bluetooth settings action. Simulated devices and remote multipoint sources should never offer Android rename.
- Compare phone and tablet artwork in the output panel. Check the selected row, the Android picker when no output is available and rapid taps during a transfer. Repeat from the app and Quick Settings.
- Emulator coverage includes the two name actions, dismissal, simulated sources, local artwork, empty output, shared sources with identical labels, earlier archive names and invalid archives. Real Bluetooth permission prompts and actual media transfers need separate hardware checks.

## Android 17 direct connections

- With Bluetooth enabled, tap the disconnected chain on a paired BOOM 2 without an OwlSwitch association. Confirm only that speaker. Verify one direct request and wait for A2DP on its address. Repeat with an existing association, a driver-backed device and another basic device. Holding the chain should still open settings.
- Cancel approval and check that no request is sent. Check a denied direct request and a timeout. Neither should automatically launch settings. A call profile or a different media device cannot confirm success.
- From standby, start BOOM 2 in Devices and in Controls. Compare the wake write with the first audio request. Verify the app does not wait for battery, firmware or power readback. Decline access and verify that power alone requires a separate tap. Check power off and passive refresh for unwanted connections. Repeat with another paired host nearby and record which gets media without explicitly switching output.

## Device list and Bluetooth shortcut (3.4.12)

- Open Device info for a basic device from the middle of the list and tap Devices again. Check that the same list position returns. Repeat after adding a basic device, in app settings under Devices and in a driver-backed card. Reselecting the tab must leave playback unchanged.
- Hold the chain in the list and in either kind of controls header. Android Bluetooth settings should open without a connection request, a card drag or a disconnect. Verify a short tap still performs a single action. Check horizontal swipes starting over the button.

## X20 and media output (3.4.13)

- Open Battery & details on two Sport X20 pairs separately with controls connected. Keep one off the media profile. Both should offer Find device with the correct pair label. Only the media-linked pair needs codec controls. EarbudFinderTest uses injected callbacks without producing sound. Hardware playback requires a separate hearing-safe setup.
- A disappearing output target gets a short grace period for discovery. A confirmed transfer wins over disappearance. A target that stays absent should release the selection lock and leave the system picker accessible.
- Compare the Quick Settings tile and the chooser with the [driver setting matrix](driver-settings.md). A3947 reads peer data internally but its current driver exposes no source-list control. The active session takes precedence over a previously cached state.

## Background and navigation checks (3.4.14)

VisualScenariosTest renders every artwork and sky combination in both themes. Pass the instrumentation argument `-e preview true` to save the grid as `files/backgrounds.png` in the test target. Check the tinted strokes on pale backgrounds and verify the corresponding preview, welcome view and controls header. In basic controls, open Device info and reselect Controls. The same product should remain selected.

## Sport X20 control contention (3.4.15)

On Android 17 with two paired Sport X20 sets, match the RFCOMM connection to the selected pair before attributing a result. Soundcore 5.0.50 displayed one model entry. Android reported an open service channel 10 for one pair while both Bluetooth links remained present.

- With Soundcore holding that channel, the initial OwlSwitch 3.4.14 dial remained pending for over 100 seconds. Ending Soundcore closed its channel but did not complete the pending dial. Start a fresh attempt after release.
- In 3.4.15 the initial dial failed cleanly after 12.03 seconds under contention. With a free channel, two new attempts reached the connected state in 0.51 and 0.97 seconds and received peer lists in 0.76 and 1.12 seconds. These are individual observations on one phone. Remote takeover remains unverified.
- Check **Retry** in the Multipoint tile after a failed connection. The initial socket has a 12-second limit. Switching products and explicit control requests retain two attempts of up to four seconds each, separated by 250 ms. Only opening a socket is retried.
- For shared sources, load a legacy list with an unnamed entry. Verify the short address suffix, remove the source, then simulate a report with a name on a second headset. The name should be visible under **Add back** without restoring the source automatically.

## Basic Bluetooth devices and UE BOOM 2 (3.4.16)

- **Marshall ACTON BLUETOOTH.** With the saved Android 12 phone connected, a saved Android 14 tablet could not establish media audio. After the phone disconnected, the tablet connected in 3.6 seconds. Disconnecting the tablet and reconnecting from the phone also worked. Neither direction required pressing Pair. This checks sequential reconnection only. There was no serial service in the observed profile list and no usable GATT session on the phone.
- **Philips TAT1209.** On Android 17, the serial port opened twice with zero unsolicited bytes in each 2.4-second observation. No command was written. Retain the basic profile until a protocol is identified.
- **[UE BOOM 2](ue-boom-2.md).** Set a time several hours ahead, verify the displayed date across midnight, then disable it. Check the speaker countdown independently. Leave it at zero. Never overwrite an existing user alarm for a test.

## BOOM 2 and Sport X20 (3.4.18)

- **BOOM 2.** See the [speaker alarm tests](ue-boom-2.md). Verify repeat mode, next day, level, player state after preview and volume restoration. Accelerated tests use a lab controller. The app requires advance notice.
- **Sport X20.** With both sources connected and the tablet holding control, the Android 17 phone could not open the vendor socket before, during or after a short Bluetooth SCO communication session. After the tablet app stopped, the phone connected in 556 ms. No phone call was placed. This test covers a local communication route only.
- After receiving a valid peer list, release control while keeping media connected. Check that the device page dates the last known sources and labels the current state unknown. Hidden and removed sources should stay hidden. A previously observed source is no proof of current control.

## Controls and BOOM 2 music alarm (3.50)

- On a paired model with device controls, use the cross in Devices to release and reacquire control. Stay on the list, check the state in Controls and verify that the Bluetooth connection and media route remain unchanged. Basic Bluetooth entries have no control button.
- Use only a speaker with no existing alarms. With the UE app stopped, schedule one music alarm, send OwlSwitch to the background and check the speaker report, media route, player state and actual sound separately. Verify the Stop notification and recheck the speaker countdown, repeat mask and Android appointments before leaving. See the [listening results](ue-boom-2.md#listening-tests-with-owlswitch-350).

## Independent sessions and quick actions (3.61)

- Pair two Sport X20 headsets with distinct display names and a Select 4 Go. With both X20 media links connected, take control of all three from Devices. Open each dashboard repeatedly. Check the name, controls and status for the selected device. Release and reacquire each cross and check that the other two still respond.
- Compare Android’s limit for audio connections with the number of verified control sessions. Move one audio link to the speaker. Verify which media link changed, then recheck the other controls. Restore the original links.
- Set an idle interval, use one device partway through and verify that the others release first. Check that leaving the app releases control only under the corresponding policy. Open the Multipoint tile, connect a second host and verify on that host. Disconnect it and check the pinned host and other headset. Restore the original preference.
- Open the information sheet. Expand Battery & details by tapping and by dragging, return to the menu and open the display name dialog. Check More, button mapping, Automation & sounds and Backup & restore with back navigation, normal and reverse portrait. Confirm that file picker cancellation returns to the same destination.


### Shared device navigation and cards

- With an audio-only speaker and two controlled headsets, swipe Controls, Sound and More. Confirm the same product order and dots. Check that selecting a product in More keeps that tab open and returning to Controls preserves the choice. Power off the speaker and check that it leaves all three carousels.
- In Sound, check noise control, available effects, presets and equalizer in that order. Release control while keeping audio, then reacquire it from Sound. A basic device should show a short explanation. Hide the BOOM 2 preset card and verify its four presets remain available in Sound.
- At large font sizes check the noise mode labels and scroll to the last EQ band. Select a saved curve, rename it and check the same band values. Cancel a deletion, then confirm one.
- Hide and reorder a card on one of two identical headsets. Check that the other keeps its layout. Restore the defaults. On BOOM 2, verify that Speaker, Sound profile and Alarm are independent. Hiding Alarm must not modify the schedule.
- Without an Android percentage, verify five-segment fallback on Select 4 Go and omit unknown unscaled readings on other models. When a percentage is available, compare Controls and Battery & details.
- With no active device, check Source devices, Appearance and Backup & restore. Change a source label or hide it and verify that the shared list updates without changing the paired hardware.

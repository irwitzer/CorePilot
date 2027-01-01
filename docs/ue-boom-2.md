# UE BOOM 2

Pair the speaker in Android, add it under **Devices** and open its card. The Bluetooth name must be UE BOOM 2. A nickname in OwlSwitch does not change model recognition.

On a Galaxy Tab running Android 14 we tested a speaker with firmware 2.4.7 on external power after setup in the official app. OwlSwitch switched it to standby, woke it again and confirmed that Android reconnected the media profile. It also changed the sound profile and restored Signature. The owner also confirmed remote start on battery power. Other firmware versions remain unverified.

## Using the controls

- For remote power, leave Bluetooth standby enabled. If the box is unreachable, switch it on manually and refresh. Complete power loss prevents remote start.
- Wait several seconds for a power change. The speaker can drop Bluetooth LE while changing state. OwlSwitch repeats the status read without repeating the command.
- If sound profiles are unavailable, close other controllers and refresh. They may be using the serial connection.
- The speaker reported 20% while Android estimated 30%. OwlSwitch displays the speaker reading.

## One-time speaker alarm

With media connected, open Controls for UE BOOM 2 and select **Set alarm**. Choose a future time at least two minutes away. An earlier time of day means tomorrow. The box counts down independently of the phone’s time zone. Refresh the panel after a clock change. Use **Disable** to clear the countdown. Check the speaker status after a connection error.

OwlSwitch uses the speaker’s own alarm and leaves its existing volume and backup tone unchanged. The alarm may be loud. Android playback, daily schedules and music selection remain with the UE app. Do not rely on the alarm for critical reminders. Setting, reading and clearing the countdown were verified without waiting for audible playback.

## Transport observations

Bluetooth LE service `61fe` reported standby as `00` and awake samples as `20` and `40`. Battery and firmware come from `2a19` and `2a28`. The app checks the bonded device and reads its state before sending a power request.

The RFCOMM Serial Port Profile uses a byte count and a big-endian command. Request 375 returns response 376 with a single preset byte. Command 377 selects Signature (0), Podcast/Vocals (1), Intimate (2) or Bass Boost (3). OwlSwitch checks the result with another request. On firmware 2.4.7 request 382 with selector 1 returns response 383 containing the selector, a status byte, a four-byte millisecond countdown and two source bytes. Selector 7 reports the repeat setting. For a one-time alarm, 384 carries selector 1, the big-endian countdown and a trailing zero. Zero milliseconds clears it. OwlSwitch checks the response and reads back the new countdown. It skips writes on unrecognised status or repeat settings and when the previous countdown has changed unexpectedly. The first four bytes of the 14-byte BLE alarm characteristic also tracked the countdown.

The speaker rejected discovery command 361 as unrecognised. A second phone did not find it during a Bluetooth scan. Pair new devices with the physical Bluetooth button. Read requests for the custom EQ table (392), the saved group flag (403) and sleep timer (418) returned six, one and two bytes respectively. Their write paths and multi-speaker grouping remain unverified.

The [implementation](../android/app/src/main/java/com/oppzippy/openscq30/ui/BoomTwo.kt) combines hardware observations with background research from [BoomSwitch](https://github.com/Shingyx/BoomSwitch), [UE BOOM protocol notes](https://github.com/countableSet/ue-boom-re) and [Bluetooth LE research](https://github.com/kancelott/ue-boom-2-bt-le-reverse-engineering).

# UE BOOM 2

Pair the speaker in Android, add it under **Devices** and open its card. The Bluetooth name must be UE BOOM 2. A nickname in OwlSwitch does not change model recognition.

On a Galaxy Tab running Android 14 we tested a speaker with firmware 2.4.7 on external power after setup in the official app. OwlSwitch switched it to standby, woke it again and confirmed that Android reconnected the media profile. It also changed the sound profile and restored Signature. Remote start on battery alone and other firmware versions remain unverified.

## Using the controls

- For remote power, leave Bluetooth standby enabled. If the box is unreachable, switch it on manually and refresh. Complete power loss prevents remote start.
- Wait several seconds for a power change. The speaker can drop Bluetooth LE while changing state. OwlSwitch repeats the status read without repeating the command.
- If sound profiles are unavailable, close other controllers and refresh. They may be using the serial connection.
- The speaker reported 20% while Android estimated 30%. OwlSwitch displays the speaker reading.

## Transport observations

Bluetooth LE service `61fe` reported standby as `00` and awake samples as `20` and `40`. Battery and firmware come from `2a19` and `2a28`. The app checks the bonded device and reads its state before sending a power request.

The RFCOMM Serial Port Profile uses a byte count and a big-endian command. Request 375 returns response 376 with a single preset byte. Command 377 selects Signature (0), Podcast/Vocals (1), Intimate (2) or Bass Boost (3). OwlSwitch checks the result with another request. Custom EQ writes, alarms and timers remain unverified.

The [implementation](../android/app/src/main/java/com/oppzippy/openscq30/ui/BoomTwo.kt) combines hardware observations with background research from [BoomSwitch](https://github.com/Shingyx/BoomSwitch), [UE BOOM protocol notes](https://github.com/countableSet/ue-boom-re) and [Bluetooth LE research](https://github.com/kancelott/ue-boom-2-bt-le-reverse-engineering).

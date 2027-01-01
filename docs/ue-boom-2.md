# UE BOOM 2

Pair the speaker in Android, add it under **Devices** and open its card. The Bluetooth name must be UE BOOM 2. A nickname in OwlSwitch does not change model recognition.

On a Galaxy Tab running Android 14 we tested a speaker with firmware 2.4.7 on external power after setup in the official app. OwlSwitch switched it to standby, woke it again and confirmed that Android reconnected the media profile. It also changed the sound profile and restored Signature. The owner also confirmed remote start on battery power. Other firmware versions remain unverified.

## Using the controls

- For remote power, leave Bluetooth standby enabled. If the box is unreachable, switch it on manually and refresh. Complete power loss prevents remote start.
- Wait several seconds for a power change. The speaker can drop Bluetooth LE while changing state. OwlSwitch repeats the status read without repeating the command.
- If sound profiles are unavailable, close other controllers and refresh. They may be using the serial connection.
- The speaker reported 20% while Android estimated 30%. OwlSwitch displays the speaker reading.

## Speaker alarm

With media connected, open Controls for UE BOOM 2. Choose **Once**, **Daily** or **Mon–Fri**, set the alarm volume and select **Set alarm** or **Edit time**. Allow at least two minutes. An earlier time of day means the next eligible day. For an active alarm you can also select **Save changes** to apply a new repeat mode or level. **Disable** clears the countdown. Check the speaker status after a connection error.

The speaker keeps its own countdown. Check the next date and time after changing time zone or crossing a daylight saving boundary. Reprogram the time if necessary. The volume scale runs from 1 to 31. Start low. **Preview** asks the speaker to resume the last media player for up to six seconds, then pause and restore the previous volume. Keep the connection open. No available player may mean a silent preview. The built-in tone can sound different.

With the UE app running on the test tablet, the alarm resumed VLC. With the UE app stopped, the speaker sounded its own alarm and VLC stayed paused. OwlSwitch programs the speaker directly. It does not schedule an Android music player or synchronise the UE app’s Android alarms. Do not rely on this for critical reminders.

## Transport observations

Bluetooth LE service `61fe` reported standby as `00` and awake samples as `20` and `40`. Battery and firmware come from `2a19` and `2a28`. The app checks the bonded device and reads its state before sending a power request.

The RFCOMM Serial Port Profile uses a byte count and a big-endian command. Request 375 returns response 376 with a single preset byte. Command 377 selects Signature (0), Podcast/Vocals (1), Intimate (2) or Bass Boost (3). OwlSwitch checks the result with another request. On firmware 2.4.7 request 382 with selector 1 returns response 383 containing the selector, a status byte, a four-byte millisecond countdown and two source bytes. Acknowledge 383 with command 0 and payload `01 7f 00`. Space the next request away from the acknowledgement. Selector 7 reports the seven-day bit mask and current index. Selector 10 reports the alarm level. Command 384 writes the same selectors. Selector 1 takes the big-endian countdown and a trailing zero. Zero milliseconds clears it. OwlSwitch checks the previous state before editing and verifies the result. The first four bytes of the 14-byte BLE alarm characteristic also tracked the countdown.

With Monday as index 0, the masks are 0 for once, 127 for daily and 31 for weekdays. An accelerated test at index 4 with mask 31 advanced to index 0 with about 72 hours remaining. The daily test advanced by about 24 hours. These are elapsed intervals on one unit.

At alarm time the speaker sent 383 with payload `40 01`. The UE app sent 384 with `05 00` and 391 with `01`. The speaker then issued AVRCP Play (0x44). Stopping used 384 with `03 00` and 391 with `02`, followed by AVRCP Pause (0x46). Preview uses 398/399 to read the current volume, 397 to set it temporarily and 391 for playback.

The speaker rejected discovery command 361 as unrecognised. A second phone did not find it during a Bluetooth scan. Pair new devices with the physical Bluetooth button. Read requests for the custom EQ table (392), the saved group flag (403) and sleep timer (418) returned six, one and two bytes respectively. Their write paths and multi-speaker grouping remain unverified.

The [implementation](../android/app/src/main/java/com/oppzippy/openscq30/ui/BoomTwo.kt) combines hardware observations with background research from [BoomSwitch](https://github.com/Shingyx/BoomSwitch), [UE BOOM protocol notes](https://github.com/countableSet/ue-boom-re) and [Bluetooth LE research](https://github.com/kancelott/ue-boom-2-bt-le-reverse-engineering).

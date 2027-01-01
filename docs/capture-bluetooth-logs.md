# Android Bluetooth capture notes

Start with the [filtered app trace](bluetooth-tests.md#collecting-evidence). Use an HCI capture only for a specific question on your own test equipment.

1. Disconnect unrelated devices and stop private calls or media. Note the original logging setting.
2. In [Developer options](https://developer.android.com/studio/debug/dev-options), enable Bluetooth HCI snoop logging. Restart Bluetooth if required by the device.
3. Reproduce one action and record its time. Generate an Android bug report, then restore the original logging setting.
4. Inspect the report locally. Common locations include `FS/data/misc/bluetooth/logs/btsnoop_hci.log` and `FS/data/log/bt/btsnoop_hci.log`. Some builds omit or redact the capture.

A report can expose names, addresses, serial numbers, paired sources and unrelated activity. Keep raw reports outside the repository and cloud sync. Share only redacted findings or synthetic test data. Remove temporary captures when finished.

"""Export only OwlSwitch's typed debug events from one explicitly selected device."""

import argparse
import csv
import re
import subprocess
import sys
from pathlib import Path

PACKAGE = "com.oppzippy.openscq30.debug"
EVENTS = frozenset("""
    AUDIO_REQUEST AUDIO_SETTINGS AUDIO_READY AUDIO_TIMEOUT
    DIRECT_CONNECT ACCEPTED REJECTED NO_ASSOCIATION
    BROWSE HEADER_DRAWN CONTROLS_DRAWN
    REQUEST CONNECTED FAILED CANCELLED DISCONNECTED NO_PERMISSION NO_ADAPTER
    NOT_PAIRED NO_SERVICE SOCKET_OPEN SOCKET_ERROR SOCKET_RETRY READ_ERROR WRITE_ERROR
    END_OF_STREAM RELEASING SLOT_FREE CONNECTING_PEER RESTORING RESTORED
    RECOVERY_FAILED SWITCH_CONFIRMED SETTINGS_REQUESTED SETTINGS_SENT SETTINGS_FAILED PEERS_UPDATED
""".split())
LINE = re.compile(r"id=([0-9]{1,19}) event=([A-Z_]+) ms=([0-9]{1,19})")


def events(lines):
    # Reject the entire line on schema drift. Never pass log messages through.
    for line in lines:
        match = LINE.fullmatch(line.strip())
        if match and match[2] in EVENTS:
            yield int(match[1]), match[2], int(match[3])


def capture(serial, port, output):
    adb = ["adb", "-P", str(port), "-s", serial]
    pid = subprocess.check_output([*adb, "shell", "pidof", "-s", PACKAGE], text=True).strip()
    if not re.fullmatch("[0-9]+", pid):
        raise SystemExit("Start the debug app first.")
    # Read a snapshot, not a continuous background recording. Never clear the system log.
    result = subprocess.run(
        [*adb, "logcat", "-d", "--pid", pid, "-v", "raw", "OwlSwitchBT:D", "*:S"],
        check=True, stdout=subprocess.PIPE, encoding="utf-8", errors="replace", timeout=30,
    )
    rows = list(events(result.stdout.splitlines()))
    if not rows:
        raise SystemExit("No connection events in the current debug process.")
    with output.open("x", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream)
        writer.writerow(["attempt", "event", "elapsed_ms"])
        writer.writerows(rows)
    print(f"Saved {len(rows)} events.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="Explicit ADB device serial")
    parser.add_argument("--port", type=int, default=5037)
    parser.add_argument("output", type=Path, help="New CSV outside the repository")
    args = parser.parse_args()
    if args.output.resolve().is_relative_to(Path(__file__).resolve().parents[1]):
        sys.exit("Keep diagnostic captures outside the repository.")
    capture(args.serial, args.port, args.output)

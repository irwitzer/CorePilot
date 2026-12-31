"""Install a tested emulator APK in the local Windows project layout."""

import argparse
import hashlib
import json
from pathlib import Path
import runpy
import shutil
import subprocess
import sys

TOOLS = Path(__file__).resolve().parent
APP = TOOLS.parents[1] / "TestApp"
LOCKED = runpy.run_path(str(TOOLS / "launcher.py"))["locked"]
FILES = {"check.py", "sha256.txt", "debug.apk"}


def select_slot(app, active):
    # The launcher holds the same lock through installation and startup.
    # Android runs a separate copy. No slot contains live Android data.
    slots = [app / f"Slot-{letter}" for letter in "ABC"]
    if active not in slots or not (active / "check.py").is_file():
        raise ValueError("Invalid active slot")
    free, previous = [], []
    for slot in slots:
        if slot == active or slot.resolve() != slot:
            continue
        try:
            files = list(slot.iterdir()) if slot.exists() else []
            if not files:
                free.append(slot)
            elif {p.name for p in files} == FILES and all(
                p.is_file() and p.resolve() == p for p in files
            ):
                previous.append(((slot / "debug.apk").stat().st_mtime_ns, slot))
        except OSError:
            continue
    return free + [slot for _, slot in sorted(previous)]


def write_json(path, data):
    pending = path.with_suffix(".tmp")
    with pending.open("x", encoding="utf-8") as stream:
        json.dump(data, stream)
    pending.replace(path)


def install(apk, expected):
    if hashlib.sha256(apk.read_bytes()).hexdigest() != expected:
        sys.exit("The input changed since testing.")
    with LOCKED(APP):
        pointer = APP / "active.json"
        active = APP / json.loads(pointer.read_text(encoding="utf-8"))["slot"]
        for slot in select_slot(APP, active):
            try:
                slot.mkdir(exist_ok=True)
                # Replace only known installation files in inactive slots.
                for source, name in [(apk, "debug.apk"), (TOOLS / "android_slot.py", "check.py")]:
                    temp = slot / (name + ".tmp")
                    with source.open("rb") as src, temp.open("xb") as dst:
                        shutil.copyfileobj(src, dst)
                    temp.replace(slot / name)
                checksum = slot / "sha256.txt"
                temp = slot / "sha256.tmp"
                with temp.open("x", encoding="ascii") as stream:
                    stream.write(expected + "\n")
                temp.replace(checksum)
            except OSError:
                continue
            subprocess.run([sys.executable, "-I", "-B", slot / "check.py"], check=True)
            write_json(pointer, {"slot": slot.name})
            pending = APP / "pending-android.json"
            pending.unlink(missing_ok=True)
            print("Active:", slot.name)
            return
        write_json(APP / "pending-android.json", {"apk": str(apk), "sha256": expected})
        sys.exit("No writable slot. Retry with the pending build after releasing the lock.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("sha256")
    args = parser.parse_args()
    install(args.apk.resolve(), args.sha256.lower())

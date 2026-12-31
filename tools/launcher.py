"""Shared start lock for the short-lived project check."""
import json
import msvcrt
from pathlib import Path
import subprocess
import sys
from contextlib import contextmanager


@contextmanager
def locked(app):
    with (app / "start.lock").open("a+b") as lock:
        lock.seek(0)
        msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        yield  # Closing the file releases the lock, including on failure.


def start(app):
    with locked(app):
        slot = json.loads((app / "active.json").read_text(encoding="utf-8"))["slot"]
        if slot not in ("Slot-A", "Slot-B", "Slot-C"):
            raise ValueError("Unbekannter TestApp-Slot")
        check = app / slot / "check.py"
        if check.resolve() != check or not check.is_file():
            raise ValueError("Ungueltiger Projektcheck")
        return subprocess.call([sys.executable, "-I", "-B", str(check)])


if __name__ == "__main__":
    sys.exit(start(Path(__file__).resolve().parent))

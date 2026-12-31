"""Entry point copied into a verified Android TestApp slot on Windows."""

import hashlib
import re
from pathlib import Path
import subprocess
import sys


def launch(slot):
    root = slot.parents[1]
    lab = root / "CodexWork/Lab/Android"
    apk = slot / "debug.apk"
    expected = hashlib.sha256(apk.read_bytes()).hexdigest()
    if apk.resolve() != apk or expected != (
        slot / "sha256.txt"
    ).read_text(encoding="ascii").strip():
        sys.exit("APK verification failed.")
    subprocess.run([sys.executable, "-I", "-B", root / "Repo/tests/check.py"], check=True)
    adb = [lab / "sdk/platform-tools/adb.exe", "-P", "5041", "-s", "emulator-5580"]

    def emulator_name():
        result = subprocess.run(
            [*adb, "emu", "avd", "name"], capture_output=True, text=True, timeout=15
        )
        return result.stdout.strip().splitlines()[:1]

    if not emulator_name():
        subprocess.run(
            ["powershell.exe", "-NoProfile", "-NonInteractive",
             "-File", lab / "Start.ps1"],
            cwd=lab, check=True, timeout=420, creationflags=subprocess.CREATE_NO_WINDOW,
        )
    if emulator_name() != ["CorePilot"]:
        sys.exit("Expected the dedicated CorePilot emulator.")
    # Avoid restarting a running session when the exact APK is already installed.
    package = "com.oppzippy.openscq30.debug"
    location = subprocess.run(
        [*adb, "shell", "pm", "path", package], text=True, capture_output=True, timeout=20
    )
    path = location.stdout.strip().removeprefix("package:")
    installed = False
    if re.fullmatch(r"/data/app/[A-Za-z0-9_=/~.+-]+/base[.]apk", path):
        digest = subprocess.run(
            [*adb, "shell", "sha256sum", path], text=True, capture_output=True, timeout=30
        )
        installed = digest.returncode == 0 and digest.stdout.split()[:1] == [expected]
    if not installed:
        subprocess.run([*adb, "install", "-r", apk], check=True, timeout=120)
    activity = "com.oppzippy.openscq30.debug/com.oppzippy.openscq30.MainActivity"
    result = subprocess.check_output(
        [*adb, "shell", "am", "start", "-W", "-n", activity], text=True, timeout=60
    )
    if "Status: ok" not in result:
        sys.exit(result)
    print("CorePilot debug app started in the headless emulator.")


if __name__ == "__main__":
    launch(Path(__file__).resolve().parent)

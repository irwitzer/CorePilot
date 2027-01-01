"""First installation only. Never replace a live slot."""
import argparse
import json
from pathlib import Path
import runpy
import shutil
import subprocess
import sys

repo = Path(__file__).resolve().parents[1]
app = repo.parent / "TestApp"
launcher = repo / "tools/launcher.py"
locked = runpy.run_path(str(launcher))["locked"]


def install():
    app.mkdir(exist_ok=True)
    with locked(app):
        if any(p.name != "start.lock" for p in app.iterdir()):
            sys.exit("TestApp ist nicht leer. Installation unveraendert.")
        source = repo / "tests/check.py"
        subprocess.run([sys.executable, "-I", "-B", str(source)], check=True)
        slot = app / "Slot-A"
        slot.mkdir()
        shutil.copyfile(source, slot / "check.py")
        shutil.copyfile(launcher, app / launcher.name)
        subprocess.run([sys.executable, "-I", "-B", str(slot / "check.py")], check=True)
        pending = app / "active.tmp"
        pending.write_text(json.dumps({"slot": slot.name}) + "\n", encoding="utf-8")
        pending.replace(app / "active.json")


def shortcut():
    subprocess.run([sys.executable, "-I", "-B", str(app / launcher.name)], check=True)
    subprocess.run(["powershell.exe", "-NoProfile", "-NonInteractive", "-Command", """
        $ErrorActionPreference = 'Stop'
        $link = (New-Object -ComObject WScript.Shell).CreateShortcut(
            (Join-Path (Get-Location) 'OwlSwitch Test.lnk'))
        $link.TargetPath = $env:ComSpec
        $link.Arguments = '/d /c "python.exe -I -B TestApp\\launcher.py & pause"'
        $link.WorkingDirectory = (Get-Location).Path
        $link.Save()
    """], cwd=app.parent, check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--shortcut", action="store_true")
    if not parser.parse_args().shortcut:
        install()
    shortcut()

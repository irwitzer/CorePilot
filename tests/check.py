"""Run from Repo/tests or an installed TestApp slot."""
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[2]
repo = root / "Repo"
print("CorePilot | Projektcheck")
if sys.version_info < (3, 10):
    sys.exit("Python ab 3.10 erforderlich")
for name in ("Backup", "CodexWork", "Local/ShadowAssets", "Release", "Repo", "TestApp"):
    if not (root / name).is_dir():
        sys.exit(f"Ordner fehlt: {name}")
for name in ("Repo/AGENTS.md", "Repo/README.md", "Repo/CHANGELOG.md",
             "../01_General/CODEX-MASTER.md", "Local/ShadowAssets/Shadow Gallery.exe"):
    if not (root / name).is_file():
        sys.exit(f"Datei fehlt: {name}")
top = subprocess.check_output(["git", "rev-parse", "--show-toplevel"], cwd=repo).decode().strip()
if not repo.samefile(top):
    sys.exit("Git-Stamm muss Repo sein")
print(f"OK | Projektstruktur und Git: {repo}")

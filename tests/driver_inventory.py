"""Generate the driver index from the registry shared by hardware and demos."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEVICES = ROOT / "lib/src/devices"


def inventory():
    source = (DEVICES / "device_model.rs").read_text(encoding="utf-8")
    names = dict(re.findall(r"^soundcore-(\w+) = (.+)$", (ROOT / "lib/i18n/en/openscq30-lib.ftl").read_text(encoding="utf-8"), re.M))
    models = re.findall(r"Soundcore(\w+),", source.split("pub enum DeviceModel {")[1].split("}")[0])
    registry = {}
    for left, driver in re.findall(r"((?:Self::Soundcore\w+\s*\|?\s*)+) =>\s*\{?\s*\$factory!\(soundcore::(\w+)\)", source):
        for model in re.findall(r"Soundcore(\w+)", left):
            registry[model] = driver
    assert sorted(registry) == sorted(models)
    rows = [
        "# OwlSwitch driver inventory",
        "",
        f"{len(models)} registry entries use {len(set(registry.values()))} Rust drivers, including the development entry. "
        "Android also handles [UE BOOM 2](ue-boom-2.md) directly. Other bonded audio devices can use basic Android controls.",
        "",
        "Regenerate with `python -I -B tests/driver_inventory.py`. The table lists direct builder calls in the driver source. "
        "Firmware and runtime state can limit availability. These entries do not imply hardware validation. "
        "TWS status describes earbud state and does not imply speaker stereo pairing.",
        "",
        "| ID | Product | Driver | Registered modules or custom handling |",
        "|---|---|---|---|",
    ]
    for model, driver in sorted(registry.items()):
        path = DEVICES / "soundcore" / (driver + ".rs")
        methods = re.findall(r"\bbuilder\s*\.([a-z_0-9]+)\(", path.read_text(encoding="utf-8"))
        modules = [m for m in dict.fromkeys(methods) if m != "module_collection"]
        description = ", ".join(f"`{m}`" for m in modules)
        if driver in ("a3118", "a31b1"):
            description = "[Custom speaker controls](" + ("motion-boom" if driver == "a3118" else "select-4-go") + ".md)"
        if driver == "a3968":
            description += ", [earbud finder](../lib/src/devices/soundcore/common/locator.rs)"
        if driver == "development":
            description = "Development registry"
        rows.append(f"| {model} | {names.get(model.lower(), model)} | [{driver}](../lib/src/devices/soundcore/{driver}.rs) | {description} |")
    return "\n".join(rows) + "\n"


if __name__ == "__main__":
    (ROOT / "docs/drivers.md").write_text(inventory(), encoding="utf-8", newline="\n")

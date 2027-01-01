"""Generate the driver index from the registry shared by hardware and demos."""
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEVICES = ROOT / "lib/src/devices"


def catalog():
    source = (DEVICES / "device_model.rs").read_text(encoding="utf-8")
    names = dict(re.findall(r"^soundcore-(\w+) = (.+)$", (ROOT / "lib/i18n/en/openscq30-lib.ftl").read_text(encoding="utf-8"), re.M))
    models = re.findall(r"Soundcore(\w+),", source.split("pub enum DeviceModel {")[1].split("}")[0])
    registry = {}
    for left, driver in re.findall(r"((?:Self::Soundcore\w+\s*\|?\s*)+) =>\s*\{?\s*\$factory!\(soundcore::(\w+)\)", source):
        for model in re.findall(r"Soundcore(\w+)", left):
            registry[model] = driver
    assert sorted(registry) == sorted(models)
    return registry, {model: names.get(model.lower(), model) for model in models}


def inventory():
    registry, names = catalog()
    models = sorted(registry)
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
        "See the [runtime matrix](driver-settings.md) for individual settings and access modes.",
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
        rows.append(f"| {model} | {names[model]} | [{driver}](../lib/src/devices/soundcore/{driver}.rs) | {description} |")
    return "\n".join(rows) + "\n"


def runtime_matrix(log):
    """Build the public matrix from demo IDs and access modes only."""
    data = defaultdict(lambda: defaultdict(set))
    for line in log.splitlines():
        if line.startswith("OWL|Soundcore"):
            model, category, setting, access = line[len("OWL|Soundcore"):].split("|")
            data[model][access].add((category, setting))
    _, products = catalog()
    if set(products) != set(data):
        raise ValueError(f"Incomplete demo run. Check {sorted(set(products) ^ set(data))}")
    rows = [
        "# Settings by model",
        "",
        "Initial state of every [registered Rust demo](drivers.md), grouped by setting access. "
        "The driver provides the access mode. Conditional entries have an ID but no value on opening. "
        "Firmware, enabled modes and connected hardware can change availability. "
        "The tables describe the driver interface. They cannot establish hardware support or Android screen coverage.",
        "",
        "The Sport X20 finder uses a separate command outside the settings registry. "
        "See also [UE BOOM 2](ue-boom-2.md) for Android-specific controls.",
        "",
        "Regenerate from a complete test log using these commands.",
        "",
        "```sh",
        "cargo test --locked -p openscq30-lib --lib demo_inventory -- --nocapture > inventory.log",
        "python -I -B tests/driver_inventory.py inventory.log",
        "```",
        "",
        "| Model | Product | Read only | Read/write | Write only | Conditional | Source list |",
        "|---|---|---:|---:|---:|---:|---|",
    ]
    modes = {"read": "Read only", "control": "Read/write", "action": "Write only", "conditional": "Conditional"}
    details = []
    for model, product in sorted(products.items()):
        settings = data[model]
        if set(settings) - set(modes):
            raise ValueError(model)
        counts = " | ".join(str(len(settings[key])) for key in modes)
        peers = ("dualConnections", "dualConnectionsDevices") in settings["control"]
        rows.append(f"| [{model}](#{model.lower()}) | {product} | {counts} | {'Yes' if peers else '—'} |")
        details.extend(["", f"## {model}", "", product, "", "| Category | Access | Setting IDs |", "|---|---|---|"])
        for category in sorted({c for entries in settings.values() for c, _ in entries}):
            for mode, title in modes.items():
                ids = sorted(s for c, s in settings[mode] if c == category)
                if ids:
                    details.append(f"| {category} | {title} | " + ", ".join(f"`{s}`" for s in ids) + " |")
    return "\n".join(rows + details) + "\n"


if __name__ == "__main__":
    if len(sys.argv) > 1:
        matrix = runtime_matrix(Path(sys.argv[1]).read_text(encoding="utf-8-sig"))
        (ROOT / "docs/driver-settings.md").write_text(matrix, encoding="utf-8", newline="\n")
    (ROOT / "docs/drivers.md").write_text(inventory(), encoding="utf-8", newline="\n")

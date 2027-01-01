#!/usr/bin/env python3
"""Scaffold a Soundcore driver in a checkout. The packet layout is a placeholder."""

import argparse
from pathlib import Path
import re
from textwrap import dedent


def insert_once(text: str, marker: str, addition: str) -> str:
    if text.count(marker) != 1:
        raise ValueError(f"Unexpected source layout near {marker!r}")
    return text.replace(marker, marker + addition)


def plan(root: Path, model: str, label: str, artwork: str) -> dict[Path, str]:
    if not re.fullmatch(r"[AD][0-9A-Z]{4,6}", model):
        raise ValueError("Expected a model code such as A3118 or D1202C")
    if not label.strip() or not label.isprintable() or any(c in label for c in "{}"):
        raise ValueError("Use a plain, single-line product name")
    if artwork not in ("speaker", "earbuds", "headphones"):
        raise ValueError("Unknown illustration")
    code = model.lower()
    devices = root / "lib/src/devices"
    registry = devices / "device_model.rs"
    modules = devices / "soundcore.rs"
    names = root / "lib/i18n/en/openscq30-lib.ftl"
    images = root / "android/app/src/main/java/com/oppzippy/openscq30/ui/Products.kt"
    current = {p: p.read_text(encoding="utf-8") for p in (registry, modules, names, images)}
    variant = f"Soundcore{model}"
    if (re.search(rf"\b{variant}\b", current[registry] + current[images])
            or f"mod {code};" in current[modules] or f"soundcore-{code} =" in current[names]):
        raise ValueError(f"Already registered: {model}")
    directory = devices / "soundcore" / code
    if directory.exists() or directory.with_suffix(".rs").exists():
        raise ValueError(f"Driver files already exist for {model}")

    # demo_mac_address uses the enum position. Append without renumbering existing models.
    enum = current[registry]
    end = enum.index("\n}", enum.index("pub enum DeviceModel {"))
    enum = enum[:end] + f"\n    {variant}," + enum[end:]
    current[registry] = insert_once(enum, "match $model {\n",
                                    f"            Self::{variant} => $factory!(soundcore::{code}),\n")
    current[modules] = insert_once(current[modules], "pub mod development;\n", f"pub mod {code};\n")
    current[names] = f"soundcore-{code} = {label.strip()}\n" + current[names]
    current[images] = insert_once(current[images], "when (model) {\n",
                                  f'    "{variant}" -> R.drawable.generic_{artwork}\n')
    return {**current, **templates(directory, model)}


def apply(changes: dict[Path, str]) -> None:
    originals = {p: p.read_bytes() if p.exists() else None for p in changes}
    written = []
    try:
        for path, content in changes.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open("x" if originals[path] is None else "w", encoding="utf-8", newline="\n") as out:
                written.append(path)
                out.write(content)
    except OSError:
        for path in reversed(written):
            if originals[path] is None:
                path.unlink(missing_ok=True)
            else:
                path.write_bytes(originals[path])
        raise


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model", nargs="?")
    parser.add_argument("label", nargs="?")
    parser.add_argument("--artwork", choices=["speaker", "earbuds", "headphones"], default="headphones")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[2]
    model = (args.model or input("Device Model: ")).upper()
    label = args.label or input("Localized Device Model: ")
    try:
        changes = plan(root, model, label, args.artwork)
        for path in changes:
            print(path.relative_to(root))
        if not args.dry_run:
            apply(changes)
            print("Replace the placeholder packet layout and test before connecting hardware.")
    except (ValueError, OSError) as exc:
        parser.error(str(exc))


def templates(directory: Path, device_model: str) -> dict[Path, str]:
    packets_dir = directory / "packets"
    inbound_dir = packets_dir / "inbound"
    files = {}

    files[directory / "packets.rs"] = dedent("""
    pub mod inbound;
    """).lstrip()

    files[packets_dir / "inbound.rs"] = dedent("""
    mod state_update;

    pub use state_update::*;
    """).lstrip()

    files[directory / "state.rs"] = dedent(f"""
    use openscq30_lib_macros::Has;

    use crate::devices::soundcore::common::structures::SerialNumber;

    use super::packets::inbound::{device_model}StateUpdatePacket;

    #[derive(Debug, Clone, PartialEq, Eq, Has)]
    pub struct {device_model}State {{
        serial_number: SerialNumber,
    }}

    impl From<{device_model}StateUpdatePacket> for {device_model}State {{
        fn from(value: {device_model}StateUpdatePacket) -> Self {{
            Self {{
                serial_number: value.serial_number,
            }}
        }}
    }}
    """).lstrip()

    files[inbound_dir / "state_update.rs"] = dedent(f"""
    use nom::{{
        IResult, Parser,
        combinator::map,
        error::{{ContextError, ParseError, context}},
    }};

    use crate::{{
        devices::soundcore::{{
            {device_model.lower()}::state::{device_model}State,
            common::{{
                macros::state_update_packet_module,
                packet::{{
                    self, Command,
                    inbound::FromPacketBody,
                    outbound::ToPacket,
                }},
                structures::SerialNumber,
            }},
        }},
    }};

    #[derive(Debug, Clone, PartialEq, Eq, Default)]
    pub struct {device_model}StateUpdatePacket {{
        pub serial_number: SerialNumber,
    }}

    impl FromPacketBody for {device_model}StateUpdatePacket {{
        type DirectionMarker = packet::InboundMarker;

        fn take<'a, E: ParseError<&'a [u8]> + ContextError<&'a [u8]>>(
            input: &'a [u8],
        ) -> IResult<&'a [u8], Self, E> {{
            context(
                "{device_model.lower()} state update packet",
                map(
                    (
                        SerialNumber::take,
                    ),
                    |(
                        serial_number,
                    )| {{
                        Self {{
                            serial_number,
                        }}
                    }},
                ),
            )
            .parse_complete(input)
        }}
    }}

    impl ToPacket for {device_model}StateUpdatePacket {{
        type DirectionMarker = packet::InboundMarker;

        fn command(&self) -> Command {{
            packet::inbound::STATE_COMMAND
        }}

        fn body(&self) -> Vec<u8> {{
            self.serial_number.bytes().collect()
        }}
    }}

    state_update_packet_module!({device_model}State, {device_model}StateUpdatePacket);
    """).lstrip()

    files[directory.with_suffix(".rs")] = dedent(f"""
    use std::collections::HashMap;

    use crate::devices::soundcore::{{
        {device_model.lower()}::{{packets::inbound::{device_model}StateUpdatePacket, state::{device_model}State}},
        common::{{
            device::fetch_state_from_state_update_packet,
            macros::soundcore_device,
            packet::outbound::{{RequestState, ToPacket}},
        }},
    }};

    mod packets;
    mod state;

    // Scaffold only. Replace the assumed serial-number layout with verified device data.

    soundcore_device!(
        {device_model}State,
        async |packet_io| {{
            fetch_state_from_state_update_packet::<{device_model}State, {device_model}StateUpdatePacket>(packet_io)
                .await
        }},
        async |builder| {{
            builder.module_collection().add_state_update();
        }},
        {{
            HashMap::from([(
                RequestState::COMMAND,
                {device_model}StateUpdatePacket::default().to_packet(),
            )])
        }},
    );
    """).lstrip()

    return files


if __name__ == "__main__":
    main()

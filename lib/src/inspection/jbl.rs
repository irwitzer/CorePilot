//! Offline decoder fixtures only. No transport, discovery rules or commands.
//! Format evidence and intentionally narrow variant boundaries are in docs/adding-devices.md.

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum Variant {
    Flip7,
    Stage320,
}

#[derive(Debug, PartialEq, Eq)]
struct Reading {
    percent: u8,
    powered: bool,
}

// A device-info page uses the same reply ID on both products. Neither that ID nor
// a plausible charge by itself is sufficient to identify the wire format.
fn decode(variant: Variant, mut bytes: &[u8]) -> Option<Reading> {
    let (mut product, mut firmware, mut battery) = (None, None, None);
    while !bytes.is_empty() {
        let [0xaa, 0x12, len, tail @ ..] = bytes else {
            return None;
        };
        let (body, remaining) = tail.split_at_checked(*len as usize)?;
        bytes = remaining;
        let [0, fields @ ..] = body else { return None };
        if fields.is_empty() {
            return None;
        }
        match variant {
            // Fixed-width tokens, one per frame on the tested Portable variant.
            Variant::Flip7 => match fields {
                [0x42, hi, lo] if product.is_none() => product = Some([*hi, *lo]),
                [0x44, level] if battery.is_none() => battery = Some(*level),
                [0x4d, a, b, c, d] if firmware.is_none() => firmware = Some(vec![*a, *b, *c, *d]),
                [0x43 | 0x47, _] => (),
                _ => return None,
            },
            // Stage 320 encodes each field as an independent length-delimited value.
            Variant::Stage320 => {
                let mut rest = fields;
                while !rest.is_empty() {
                    let [tag, size, data @ ..] = rest else {
                        return None;
                    };
                    let (value, tail) = data.split_at_checked(*size as usize)?;
                    rest = tail;
                    match (*tag, value) {
                        (0x31, [hi, lo]) if product.is_none() => product = Some([*hi, *lo]),
                        (0x33, [level]) if battery.is_none() => battery = Some(*level),
                        (0x41, [a, b, c]) if firmware.is_none() => {
                            firmware = Some(vec![*a, *b, *c])
                        }
                        (0x31 | 0x33 | 0x41, _) => return None,
                        _ => (), // Skip unrelated values, including all identifying data.
                    }
                }
            }
        }
    }
    let expected: ([u8; 2], &[u8]) = match variant {
        Variant::Flip7 => ([0x21, 0x07], &[0, 7, 2, 0]),
        Variant::Stage320 => ([0x20, 0xdd], &[4, 0, 0]),
    };
    if (product?, firmware?.as_slice()) != expected {
        return None;
    }
    let level = battery?;
    let percent = level & 0x7f;
    (percent <= 100).then_some(Reading {
        percent,
        powered: level & 0x80 != 0,
    })
}

// Generated, non-identifying packets with an arbitrary charge, no names or addresses.
const PORTABLE: &[u8] = &[
    0xaa, 0x12, 3, 0, 0x44, 0x2d, 0xaa, 0x12, 4, 0, 0x42, 0x21, 7, 0xaa, 0x12, 6, 0, 0x4d, 0, 7, 2,
    0,
];
const PARTY: &[u8] = &[
    0xaa,
    0x12,
    13,
    0,
    0x41,
    3,
    4,
    0,
    0,
    0x33,
    1,
    0x80 | 72,
    0x31,
    2,
    0x20,
    0xdd,
];

#[test]
fn t26_same_reply_id_different_wire_formats() {
    for (variant, own, other, percent, powered) in [
        (Variant::Flip7, PORTABLE, PARTY, 45, false),
        (Variant::Stage320, PARTY, PORTABLE, 72, true),
    ] {
        assert_eq!(decode(variant, own), Some(Reading { percent, powered }));
        assert_eq!(decode(variant, other), None);
        for n in 0..own.len() {
            assert_eq!(decode(variant, &own[..n]), None);
        }
        assert_eq!(decode(variant, &[own, own].concat()), None);
        assert_eq!(decode(variant, &[own, other].concat()), None);
    }
}

#[test]
fn t26_reject_spliced_frames_invalid_lengths_and_unverified_variants() {
    for (variant, data, changes) in [
        (
            Variant::Flip7,
            PORTABLE,
            [(1, 0x13), (2, 2), (3, 1), (5, 101), (12, 8), (21, 1)],
        ),
        (
            Variant::Stage320,
            PARTY,
            [(1, 0x11), (2, 12), (5, 7), (8, 1), (11, 127), (15, 0xde)],
        ),
    ] {
        for (index, bad) in changes {
            let mut changed = data.to_vec();
            changed[index] = bad;
            assert_eq!(decode(variant, &changed), None, "invalid byte {index}");
        }
    }
}

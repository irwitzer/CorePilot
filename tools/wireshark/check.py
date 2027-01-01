"""Synthetic Android HCI log. No adapter or recorded device data needed."""
import argparse
from pathlib import Path
import struct
import subprocess
import tempfile


def message(code, body=b"", inbound=False, checksum=True):
    header = bytes.fromhex("09ff000001" if inbound else "08ee000000")
    packet = header + struct.pack(">H", code) + struct.pack("<H", len(body) + 9 + checksum) + body
    return packet + bytes([sum(packet) % 256]) if checksum else packet


def capture():
    output = bytearray(b"btsnoop\0" + struct.pack(">II", 1, 1002))
    counter = 0

    def acl(data, cid, incoming=False):
        nonlocal counter
        counter += 1
        data = b"\x02" + struct.pack("<HHHH", 0x2001, len(data) + 4, len(data), cid) + data
        output.extend(struct.pack(">IIIIQ", len(data), len(data), int(incoming), 0,
                                  0x00dcddb30f2f8000 + counter * 10000))
        output.extend(data)

    def att(payload):
        acl(b"\x12\x42\x00" + payload, 4)

    def rfcomm(payload, inbound=False):
        header = bytes([0x0b, 0xef])
        crc = 255
        for byte in header:
            crc ^= byte
            for _ in range(8):
                crc = (crc >> 1) ^ (0xe0 if crc & 1 else 0)
        acl(header + bytes([len(payload)*2 + 1]) + payload + bytes([255-crc]),
            0x40 if inbound else 0x41, inbound)

    acl(bytes.fromhex("0201040003004000"), 1)
    acl(bytes.fromhex("030108004100400000000000"), 1, True)
    rfcomm(message(0x0103))
    rfcomm(message(0x0b01, b"\x01\x01\x0b\x01ABCDEFPC\0", True), True)
    rfcomm(message(0x0b83, b"ABCDEF") + message(0x0186, b"\x01", True))
    rfcomm(b"unrelated")
    att(message(0xabcd, b"test"))
    att(message(0x0104)[:-1] + b"\x00")
    att(bytes.fromhex("08ee00000001010000"))
    att(message(0x0105)[:-1])
    att(message(0x0105, checksum=False))
    att(message(0x0b01, b"\x01\x01\x00", True))
    att(message(0x0101) + b"abc")
    att(b"unrelated")
    sample = message(0x0601, b"\x11\x22\x33")
    rfcomm(sample[:10])
    rfcomm(sample[10:])
    att(message(0x0b84, b"\x01"))
    att(message(0x0181, b"\x13", checksum=False))
    rfcomm(sample[:6])
    rfcomm(message(0x0102, inbound=True), True)
    rfcomm(sample[6:9])
    rfcomm(sample[9:])
    # Header boundaries and unrelated data must never generate Lua exceptions.
    for n in range(len(sample)):
        att(sample[:n])
    status = bytes([3, 0, 1, 0] + [80]*9 + [0, 21, 1, 3]) + b"00.55DEMO000000000000"
    att(message(0x0106, status, True))
    att(message(0x0189))
    go = bytes([19, 3, 0, 0, 1, 1, 3]) + b"4.3.6DEMO000000000000"
    go += bytes(6) + bytes([120, 7, 20])*9 + bytes([254, 1, 255])
    att(message(0x0101, go, True))
    band = message(0x0288, bytes([254, 0, 8, 70, 7, 20]))
    acl(bytes.fromhex("55ff2101") + band + b"\x82", 0x53)
    return output


def check(tshark, folder):
    path = folder / "test.btsnoop"
    path.write_bytes(capture())
    fields = ["frame.number", "_ws.lua.error", "soundcore.command", "soundcore.inbound",
              "soundcore.connected", "soundcore.peer", "soundcore.peer_name",
              "soundcore.checksum_ok", "soundcore.unknown", "soundcore.invalid",
              "soundcore.incomplete", "soundcore.start_frame", "soundcore.multipoint",
              "soundcore.body", "soundcore.boom.firmware", "soundcore.boom.level",
              "soundcore.boom.volume", "soundcore.boom.timer", "soundcore.boom.bass",
              "soundcore.go.gain", "soundcore.go.mask", "soundcore.go.tone"]

    def read(*args):
        command = [tshark, "-r", str(path), "-T", "fields", *args]
        for field in fields:
            command.extend(["-e", field])
        process = subprocess.run(command, capture_output=True, timeout=20, check=True)
        if b"Lua:" in process.stderr:
            raise RuntimeError(process.stderr.decode(errors="replace"))
        lines = process.stdout.decode().splitlines()
        result = {}
        for line in lines:
            number, error, *values = line.split("\t")
            assert not error, line
            result[int(number)] = dict(zip([key.split(".")[-1] for key in fields[2:]], values, strict=True))
        return result

    rows = read()
    assert len(rows) == 39 and read("-2") == rows
    assert rows[3]["command"] == "0x0103" and rows[3]["checksum_ok"] == "True"
    assert rows[4]["peer_name"] == "PC" and rows[4]["connected"] == "True"
    assert rows[5]["command"] == "0x0b83,0x0186" and rows[5]["inbound"] == "False,True"
    assert rows[5]["peer"] == "41:42:43:44:45:46"
    assert all(not any(rows[i].values()) for i in [1, 2, 6, 14])
    assert rows[7]["unknown"] == "True" and rows[8]["checksum_ok"] == "False"
    assert rows[9]["invalid"] and rows[10]["incomplete"] and rows[11]["incomplete"]
    assert rows[12]["invalid"] and rows[13]["incomplete"] and rows[15]["incomplete"]
    assert rows[16]["start_frame"] == "15" and rows[16]["checksum_ok"] == "True"
    assert rows[17]["multipoint"] == "True"
    assert rows[20]["command"] == "0x0102"
    assert rows[22]["start_frame"] == "19" and rows[22]["checksum_ok"] == "True"
    plain = read("-o", "soundcore.checksum:FALSE")
    assert plain[18]["body"] == "13" and not plain[18]["checksum_ok"]
    assert not plain[11]["incomplete"]
    assert set(read("-Y", "soundcore.unknown == 1")) == {7, 36, 37}
    boom = read("-o", "soundcore.motion_boom:TRUE")
    assert not rows[36]["firmware"] and boom[36]["firmware"] == "00.55"
    assert [boom[36][k] for k in ("level", "volume", "timer", "bass")] == ["3", "21", "3", "True"]
    assert boom[37]["unknown"] == "False" and boom[37]["checksum_ok"] == "True"
    go = read("-o", "soundcore.select_go:TRUE")
    assert go[38]["tone"] == "1" and go[38]["gain"].split(",") == ["120"]*9
    assert go[39]["mask"] == "0x0008" and go[39]["gain"] == "70"
    assert not rows[39]["command"]
    print("OK | 39 synthetic HCI packets, one and two passes, filters and both checksum modes")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("tshark")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        check(args.tshark, Path(tmp))

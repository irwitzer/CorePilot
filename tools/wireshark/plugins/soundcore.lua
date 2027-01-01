-- Passive Soundcore postdissector. Command bytes follow common/packet.rs.
-- Inspect only exposed RFCOMM data and ATT values. Leave other dissectors intact.
local commands = {
    [0x0101] = "State",
    [0x0102] = "TWS status",
    [0x0103] = "Battery level",
    [0x0104] = "Charging status",
    [0x0105] = "Firmware version and serial number",
    [0x010f] = "Chinese voice prompt",
    [0x0110] = "Voice prompt",
    [0x0111] = "Gaming mode",
    [0x017f] = "LDAC status",
    [0x0181] = "Wear detection / auto play or A3116 volume",
    [0x0183] = "Touch tone or A3116 power timer",
    [0x0185] = "Power off (A3116)",
    [0x0186] = "Set auto power off",
    [0x0187] = "Set gaming mode",
    [0x018c] = "Set wearing tone",
    [0x0190] = "Set voice prompt",
    [0x01ff] = "Set LDAC",
    [0x0281] = "Set equalizer",
    [0x0283] = "Set equalizer with DRC or A3116 adjustments",
    [0x0286] = "Set surround sound",
    [0x0386] = "Set equalizer and HearID (legacy)",
    [0x0387] = "Set equalizer and HearID",
    [0x0461] = "Multi-function button long press (D1402)",
    [0x0481] = "Set button configuration",
    [0x0482] = "Reset button configuration",
    [0x0483] = "Set button enabled",
    [0x0484] = "Set button action",
    [0x0485] = "Set press sensitivity",
    [0x0486] = "Set touch lock",
    [0x0601] = "Sound modes",
    [0x0681] = "Set sound modes",
    [0x0682] = "Set ambient sound mode cycle",
    [0x0b01] = "Multipoint sources",
    [0x0b81] = "Disconnect multipoint source",
    [0x0b82] = "Connect multipoint source",
    [0x0b83] = "Forget multipoint source",
    [0x0b84] = "Set multipoint enabled",
    [0x1081] = "Set spatial audio",
    [0x1082] = "Set low battery prompt",
    [0x1083] = "Ambient sound prompt",
    [0x1085] = "Gaming mode (A3947)",
    [0x1086] = "Sound leak compensation",
    [0x1094] = "Button enablement",
    [0x2081] = "Volume monitoring interval",
    [0x2082] = "High volume limit",
}

-- The same command number has different meanings on headphones.
-- Enable explicitly for a capture of the A3118 service.
local boom = {
    [0x0102] = "Battery level (raw)",
    [0x0103] = "Status byte 1 (unconfirmed)",
    [0x0104] = "Equalizer state",
    [0x0106] = "Motion Boom status",
    [0x0108] = "Playback status",
    [0x0109] = "Volume",
    [0x010a] = "BassUp",
    [0x0182] = "Set equalizer",
    [0x0183] = "Set voice prompts",
    [0x0184] = "Set power-off timer",
    [0x0187] = "Toggle playback",
    [0x0188] = "Set volume",
    [0x0189] = "Power off",
    [0x018a] = "Set BassUp",
    [0x0401] = "Secondary data block (unconfirmed)",
}

local proto = Proto("Soundcore", "Soundcore Protocol")
local go = {
    [0x0101]="Select 4 Go status", [0x0103]="Battery level", [0x0109]="Volume report",
    [0x0121]="Playback report", [0x0186]="Auto power off", [0x0188]="Set volume",
    [0x0190]="Set prompt tone", [0x0191]="Playback key", [0x020b]="EQ status",
    [0x0288]="Set EQ band", [0x028b]="Select EQ profile",
}
local f = {
    go_level = ProtoField.uint8("soundcore.go.level", "Battery level (raw)"),
    go_volume = ProtoField.uint8("soundcore.go.volume", "Volume"),
    go_play = ProtoField.uint8("soundcore.go.playing", "Playback"),
    go_tone = ProtoField.uint8("soundcore.go.tone", "Prompt tone"),
    go_auto = ProtoField.uint8("soundcore.go.auto", "Auto power off enabled"),
    go_timer = ProtoField.uint8("soundcore.go.timer", "Timer index",base.DEC,{[0]="5 min",[1]="10 min",[2]="20 min",[3]="60 min"}),
    go_fw = ProtoField.string("soundcore.go.firmware", "Firmware"),
    go_eq = ProtoField.uint8("soundcore.go.eq", "EQ profile",base.DEC,{[0]="Signature",[1]="Balanced",[2]="Treble",[3]="Bass Boost",[254]="Custom"}),
    go_mask = ProtoField.uint16("soundcore.go.mask", "Band mask", base.HEX),
    go_gain = ProtoField.uint8("soundcore.go.gain", "Gain (120 = 0 dB)"),
    level = ProtoField.uint8("soundcore.boom.level", "Battery level (raw)"),
    bass = ProtoField.bool("soundcore.boom.bass", "BassUp"),
    preset = ProtoField.uint8("soundcore.boom.eq", "EQ mode", base.DEC, {[0]="Signature",[1]="Voice",[2]="Treble",[3]="Balanced",[254]="Custom"}),
    bands = ProtoField.bytes("soundcore.boom.bands", "Custom EQ (80 = neutral)", base.SPACE),
    volume = ProtoField.uint8("soundcore.boom.volume", "Volume"),
    playing = ProtoField.bool("soundcore.boom.playing", "Playback flag"),
    prompts = ProtoField.bool("soundcore.boom.prompts", "Voice prompts"),
    timer = ProtoField.uint8("soundcore.boom.timer", "Power-off timer", base.DEC, {[0]="5 min",[1]="10 min",[2]="30 min",[3]="60 min"}),
    firmware = ProtoField.string("soundcore.boom.firmware", "Firmware"),
    direction = ProtoField.bytes("soundcore.direction", "Direction", base.SPACE),
    inbound = ProtoField.bool("soundcore.inbound", "From device"),
    command = ProtoField.uint16("soundcore.command", "Command", base.HEX, commands),
    unknown = ProtoField.bool("soundcore.unknown", "Unmapped command"),
    size = ProtoField.uint16("soundcore.message_length", "Length"),
    body = ProtoField.bytes("soundcore.body", "Body", base.SPACE),
    checksum = ProtoField.uint8("soundcore.checksum", "Checksum", base.HEX),
    valid = ProtoField.bool("soundcore.checksum_ok", "Checksum matches"),
    total = ProtoField.uint8("soundcore.parts", "Source list parts"),
    part = ProtoField.uint8("soundcore.part", "Source list part"),
    peer = ProtoField.ether("soundcore.peer", "Source address"),
    name = ProtoField.string("soundcore.peer_name", "Source name"),
    live = ProtoField.bool("soundcore.connected", "Connected"),
    enabled = ProtoField.bool("soundcore.multipoint", "Multipoint enabled"),
    fragment = ProtoField.bytes("soundcore.fragment", "Incomplete message"),
    first = ProtoField.framenum("soundcore.start_frame", "Message started in"),
}
proto.fields = f
proto.prefs.select_go = Pref.bool("Select 4 Go A31B1", false, "Select 4 Go overrides Motion Boom on this capture")
proto.prefs.motion_boom = Pref.bool("Motion Boom A3118", false, "Use speaker command names for this capture")
proto.prefs.checksum = Pref.bool("Expect checksum suffix", true, "Disable for formats without checksum, such as A3116")
local malformed = ProtoExpert.new("soundcore.invalid", "Invalid length or source list", expert.group.MALFORMED, expert.severity.ERROR)
local incomplete = ProtoExpert.new("soundcore.incomplete", "Incomplete Soundcore frame", expert.group.REASSEMBLE, expert.severity.NOTE)
local mismatch = ProtoExpert.new("soundcore.mismatch", "Checksum mismatch or different format", expert.group.CHECKSUM, expert.severity.WARN)
proto.experts = { malformed, incomplete, mismatch }

local out, incoming = "\x08\xee\0\0\0", "\x09\xff\0\0\1"
local function signature(buf, pos)
    if buf:len() - pos < 5 then return nil end
    local prefix = buf(pos, 5):raw()
    if prefix == incoming then return true end
    if prefix == out then return false end
end

local function sources(tree, buf, pos, stop)
    if stop - pos < 2 then tree:add_proto_expert_info(malformed) return end
    local count, index = buf(pos, 1):uint(), buf(pos + 1, 1):uint()
    tree:add(f.total, buf(pos, 1))
    tree:add(f.part, buf(pos + 1, 1))
    if index < 1 or index > count then tree:add_proto_expert_info(malformed) return end
    pos = pos + 2
    while pos < stop do
        local n = buf(pos, 1):uint()
        if n < 8 or stop - pos < 8 or buf(pos + 1, 1):uint() > 1 then
            tree:add_proto_expert_info(malformed)
            return
        end
        if n > stop - pos then
            tree:add_proto_expert_info(incomplete, "Short final source name or padding")
            n = stop - pos
        end
        local peer = tree:add(f.peer, buf(pos + 2, 6))
        peer:add(f.live, buf(pos + 1, 1), buf(pos + 1, 1):uint() == 1)
        if n > 8 then
            local name = buf(pos + 8, n - 8)
            peer:add(f.name, name, (name:raw():gsub("%z.*", "")))
        end
        pos = pos + n
    end
end

local function decode(tree, buf, pos, size, inbound)
    local code = buf(pos + 5, 2):uint()
    local labels = proto.prefs.select_go and go or proto.prefs.motion_boom and boom or commands
    local name = labels[code] or string.format("Unknown 0x%04x", code)
    local node = tree:add(proto, buf(pos, size), "Soundcore · " .. name)
    node:add(f.direction, buf(pos, 5)):append_text(inbound and " (Inbound)" or " (Outbound)")
    node:add(f.inbound, inbound):set_generated()
    local cmd = node:add(f.command, buf(pos + 5, 2))
    if labels ~= commands then cmd:set_text(string.format("Command: %s (0x%04x)", name, code)) end
    node:add(f.unknown, labels[code] == nil):set_generated()
    node:add_le(f.size, buf(pos + 7, 2))
    local start, stop = pos + 9, pos + size
    local suffix = proto.prefs.checksum and size > 9
    if suffix then stop = stop - 1 end
    local n = stop - start
    if n > 0 then node:add(f.body, buf(start, n)) end
    if suffix then
        local raw, sum = buf(pos, size - 1):raw(), 0
        for i = 1, #raw do sum = sum + raw:byte(i) end
        local ok = sum % 256 == buf(stop, 1):uint()
        node:add(f.checksum, buf(stop, 1))
        node:add(f.valid, ok):set_generated()
        if not ok then
            node:add_proto_expert_info(mismatch, string.format("Expected 0x%02x. Check checksum preference", sum % 256))
            return name
        end
    elseif proto.prefs.checksum then
        node:add_proto_expert_info(incomplete, "No checksum suffix. Check model format")
    end
    if proto.prefs.select_go then
        local function byte(field, off) node:add(field, buf(start + off, 1)) end
        if inbound and (code == 0x0101 or code == 0x020b) and n == 64 then
            byte(f.go_volume,0)
            byte(f.go_level,1)
            byte(f.go_play,3)
            byte(f.go_tone,4)
            byte(f.go_auto,5)
            byte(f.go_timer,6)
            node:add(f.go_fw,buf(start + 7,5))
            byte(f.go_eq,33)
            for i = 0,8 do byte(f.go_gain,34 + i*3) end
        elseif code == 0x0288 and n == 6 then
            byte(f.go_eq,0)
            node:add(f.go_mask,buf(start + 1,2))
            byte(f.go_gain,3)
        elseif code == 0x0186 and n == 2 then
            byte(f.go_auto,0)
            byte(f.go_timer,1)
        elseif n == 1 then
            if code == 0x028b then byte(f.go_eq,0)
            elseif code == 0x0103 then byte(f.go_level,0)
            elseif code == 0x0121 then byte(f.go_play,0)
            elseif code == 0x0190 then byte(f.go_tone,0)
            elseif code == 0x0188 or code == 0x0109 then byte(f.go_volume,0) end
        end
    elseif proto.prefs.motion_boom then
        local function flag(field, offset)
            local byte = buf(start + offset, 1)
            node:add(field, byte, byte:uint() ~= 0)
        end
        local function eq(offset)
            node:add(f.preset, buf(start + offset, 1))
            node:add(f.bands, buf(start + offset + 1, 9))
        end
        if code == 0x0106 and inbound and n == 38 then
            node:add(f.level, buf(start, 1))
            flag(f.bass, 2)
            eq(3)
            flag(f.playing, 13)
            node:add(f.volume, buf(start + 14, 1))
            flag(f.prompts, 15)
            node:add(f.timer, buf(start + 16, 1))
            node:add(f.firmware, buf(start + 17, 5))
        elseif n == 10 and (code == 0x0182 or code == 0x0104) then eq(0)
        elseif n == 1 then
            if code == 0x0183 then flag(f.prompts, 0)
            elseif code == 0x0184 then node:add(f.timer, buf(start, 1))
            elseif code == 0x0188 or code == 0x0109 then node:add(f.volume, buf(start, 1))
            elseif code == 0x018a or code == 0x010a then flag(f.bass, 0)
            elseif code == 0x0108 then flag(f.playing, 0)
            elseif code == 0x0102 then node:add(f.level, buf(start, 1)) end
        end
    elseif code == 0x0b01 and inbound and n > 0 then
        sources(node, buf, start, stop)
    elseif not inbound and code >= 0x0b81 and code <= 0x0b83 and n == 6 then
        node:add(f.peer, buf(start, 6))
    elseif not inbound and code == 0x0b84 and n == 1 and buf(start, 1):uint() <= 1 then
        node:add(f.enabled, buf(start, 1), buf(start, 1):uint() == 1)
    end
    return name
end

-- Only join fragments from the same directed HCI link and RFCOMM channel.
-- A fresh header wins over an unfinished message. Never join separate ATT values.
local dlci = Field.new("btrfcomm.dlci")
local handle = Field.new("bthci_acl.chandle")
local direction = Field.new("hci_h4.direction")
local cid = Field.new("btl2cap.cid")
local data = Field.new("data.data")
local opaque = Field.new("btl2cap.payload")
local att = Field.new("btatt.value")
local pending, replay, slots, nextslot, active
local function reset()
    pending, replay, slots, nextslot, active = {}, {}, {}, 1, 0
end
proto.init = reset
reset()

local function dissect(buf, pinfo, tree, key)
    local frame = pinfo.number
    local prev
    if key then
        if pinfo.visited then
            local prior = replay[frame]
            if prior and prior.key == key then prev = prior end
        else
            local prior = pending[key]
            if prior then
                pending[key], active = nil, active - 1
                if frame > prior.frame and frame - prior.frame < 512 and signature(buf, 0) == nil then
                    prev = prior
                    if slots[nextslot] then replay[slots[nextslot]] = nil end
                    slots[nextslot], replay[frame] = frame, prior
                    nextslot = nextslot % 128 + 1
                end
            end
        end
    end
    if prev then
        local bytes = ByteArray.new(prev.raw, true)
        bytes:append(buf:bytes())
        buf = bytes:tvb("Soundcore fragments")
    end
    local pos, size, count = 0, buf:len(), 0
    while pos < size do
        local inbound = signature(buf, pos)
        if inbound == nil then
            if pos > 0 then
                tree:add(proto, buf(pos), "Soundcore trailing bytes"):add_proto_expert_info(incomplete)
            end
            return
        end
        pinfo.cols.protocol = "SOUNDCORE"
        local length = size - pos >= 9 and buf(pos + 7, 2):le_uint() or nil
        if length and length < 9 then
            tree:add(proto, buf(pos), "Invalid Soundcore length"):add_proto_expert_info(malformed)
            return
        end
        if not length or length > size - pos then
            local node = tree:add(proto, buf(pos), "Partial Soundcore message")
            node:add(f.fragment, buf(pos))
            node:add_proto_expert_info(incomplete)
            if key and not pinfo.visited and size - pos <= 16384 then
                if active >= 32 then pending, active = {}, 0 end
                pending[key] = {key = key, raw = buf(pos):raw(), frame = prev and prev.frame or frame}
                active = active + 1
            end
            return
        end
        local name = decode(tree, buf, pos, length, inbound)
        if prev then tree:add(f.first, prev.frame):set_generated() end
        prev = nil
        if count < 4 then pinfo.cols.info:append(" · " .. name) end
        pos, count = pos + length, count + 1
    end
end

function proto.dissector(_, pinfo, tree)
    local channel = dlci()
    if channel then
        local raw = data()
        if not raw then return end
        local h, d, c = handle(), direction(), cid()
        local key
        if h and d and c then
            key = table.concat({h.value, d.value, c.value, channel.value}, "/")
        end
        dissect(raw.range:tvb(), pinfo, tree, key)
    else
        -- Captures started mid-session can lack L2CAP channel negotiation.
        -- Accept only complete short UIH frames with a full Soundcore signature.
        local raw = opaque()
        if raw and raw.len >= 14 and (proto.prefs.select_go or proto.prefs.motion_boom) then
            local buf = raw.range:tvb()
            local ctrl, size = buf(1,1):uint(), buf(2,1):uint()
            local offset = ctrl == 0xff and 4 or 3
            local count = math.floor(size / 2)
            if (ctrl == 0xef or ctrl == 0xff) and size % 2 == 1 and buf(0,1):uint() % 2 == 1
                and count + offset + 1 == raw.len and signature(buf,offset) ~= nil then
                dissect(buf(offset,count):tvb(),pinfo,tree,nil)
                return
            end
        end
        local value = att()
        if value and value.len >= 5 then dissect(value.range:tvb(), pinfo, tree, nil) end
    end
end

register_postdissector(proto)

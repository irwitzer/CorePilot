# Soundcore driver notes

OwlSwitch uses the OpenSCQ30 Rust drivers. For a new model, start with [the device checklist](adding-devices.md#add-a-verified-soundcore-model). Follow the [upstream contribution guidance](request-soundcore-device.md) for untested hardware.

## Comparing device state

Many models return several settings in one state update. Record the model and firmware, then compare the state before and after a single reversible change. Confirm the result with a fresh read. Follow the [capture and privacy checklist](capture-bluetooth-logs.md) and use the [Wireshark dissector](../tools/wireshark/plugins/soundcore.lua) locally. Keep only synthetic fixtures in the repository.

## Common fields

These examples describe layouts observed in existing OpenSCQ30 drivers. Verify byte positions, lengths and ranges independently on each model.

- **Earbuds.** Some models use two bytes for the host earbud (0 left, 1 right) and the true wireless stereo connection (0 single, 1 both). Test single-earbud operation independently.
- **Sound modes.** Check one mode at a time and verify the active value in the next state update.
- **Equalizer.** Some eight-band models use preset bytes `00 00` for Neutral and `FE FE` for Custom. A band value of 120 represents 0 dB with increments of 0.1 dB. Check for extra bands and separate left and right values. The [nine-band speakers](motion-boom.md) have a different layout.
- **Buttons.** An enable byte and an action byte may each pack separate single-earbud and stereo values into their upper and lower four bits. Check the [Sport X20 driver](../lib/src/devices/soundcore/a3968.rs) for a concrete example.
- **Identifiers.** Check firmware separately from any serial number. Use synthetic values in test fixtures, including saved source names and addresses.

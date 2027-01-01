//! Select 4 Go A31B1. Verified against firmware 4.3.6.
use crate::{
    api::{
        device,
        settings::{
            self, CategoryId, Setting,
            SettingId::{self, *},
            Value,
        },
    },
    connection::RfcommServiceSelectionStrategy,
    devices::soundcore::common::{
        device::SoundcoreDeviceConfig,
        macros::soundcore_device,
        modules::speaker::{self, Curves, Speaker, Write, choice, info, select},
        packet::{self, Command},
        settings_manager::{SettingHandler, SettingHandlerError, SettingHandlerResult},
    },
};
use async_trait::async_trait;
use std::collections::HashMap;

use uuid::uuid;

const STATUS: Command = Command([1, 1]);
const TIMERS: [&str; 5] = ["Off", "5min", "10min", "20min", "60min"];
const NAMES: [&str; 5] = ["Signature", "Balanced", "Treble", "Bass Boost", "Custom"];
const FREQUENCIES: [u16; 9] = [80, 150, 300, 600, 1200, 2500, 5000, 9800, 20000];
const CONFIG: SoundcoreDeviceConfig = SoundcoreDeviceConfig {
    checksum_kind: packet::ChecksumKind::Suffix,
    rfcomm_service_selection_strategy: RfcommServiceSelectionStrategy::Constant(uuid!(
        "0cf12d31-fac3-4553-bd80-d6832e7b31b1"
    )),
};

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Go {
    data: [u8; 64],
    refresh: bool,

    playback: Option<bool>,
}
fn invalid() -> device::Error {
    device::Error::from(Box::<dyn std::error::Error + Send + Sync>::from(
        "Unexpected Select 4 Go status",
    ))
}
// Bytes 34..61 contain nine gain/parameter/parameter triples. Preserve the
// two device-provided filter parameters whenever a gain is edited.
const BANDS: std::ops::Range<usize> = 34..61;

fn bands(data: &[u8; 64]) -> &[[u8; 3]] {
    data[BANDS].as_chunks::<3>().0
}

fn bands_mut(data: &mut [u8; 64]) -> &mut [[u8; 3]] {
    data[BANDS].as_chunks_mut::<3>().0
}

impl Go {
    fn parse(body: &[u8]) -> device::Result<Self> {
        let data: [u8; 64] = body.try_into().map_err(|_| invalid())?;
        if data[0] > 31
            || data[3..6].iter().any(|&v| v > 1)
            || data[6] > 3
            || !matches!(data[33], 0..=3 | 254)
            || bands(&data).iter().any(|b| !(60..=180).contains(&b[0]))
            || !data[7..12].iter().enumerate().all(|(i, b)| {
                if i == 1 || i == 3 {
                    *b == b'.'
                } else {
                    b.is_ascii_digit()
                }
            })
        {
            return Err(invalid());
        }
        Ok(Self {
            data,
            refresh: false,

            playback: None,
        })
    }
    fn demo() -> Self {
        let mut data = [0; 64];
        data[..7].copy_from_slice(&[19, 3, 0, 0, 0, 1, 3]);
        data[7..12].copy_from_slice(b"4.3.6");
        data[12..28].copy_from_slice(b"DEMO000000000000");
        for band in bands_mut(&mut data) {
            band.copy_from_slice(&[120, 7, 20]);
        }
        Self::parse(&data).unwrap()
    }
    fn writes(&self, before: &Self) -> Vec<packet::Outbound> {
        let mut packets = Vec::new();
        let a = &self.data;
        let b = &before.data;
        if a[33] != b[33] {
            packets.push(packet::Outbound::new(Command([2, 0x8b]), vec![a[33]]));
        }
        // One-hot big-endian mask, followed by gain and the speaker's own two parameters.
        for (i, (band, old)) in bands(a).iter().zip(bands(b)).enumerate() {
            if band != old {
                let [hi, lo] = (1u16 << i).to_be_bytes();
                packets.push(packet::Outbound::new(
                    Command([2, 0x88]),
                    vec![254, hi, lo, band[0], band[1], band[2]],
                ));
            }
        }
        for (i, cmd) in [(0, 0x88), (4, 0x90)] {
            if a[i] != b[i] {
                packets.push(packet::Outbound::new(Command([1, cmd]), vec![a[i]]));
            }
        }
        if a[5..7] != b[5..7] {
            packets.push(packet::Outbound::new(Command([1, 0x86]), a[5..7].to_vec()));
        }
        if self.playback.is_some() {
            packets.push(packet::Outbound::new(Self::MEDIA_KEY, vec![0]));
        }
        packets
    }
}

use super::common::modules::equalizer::custom_equalizer_profile_store::CustomEqualizerProfileStore;
struct Controls(&'static [SettingId]);
#[async_trait]
impl SettingHandler<Go> for Controls {
    fn settings(&self) -> Vec<SettingId> {
        self.0.to_vec()
    }
    fn get(&self, state: &Go, id: &SettingId) -> Option<Setting> {
        let b = &state.data;
        Some(match id {
            BatteryLevel => info(b[1].to_string()),
            FirmwareVersion => info(String::from_utf8_lossy(&b[7..12]).into_owned()),
            SerialNumber => info(
                String::from_utf8_lossy(&b[12..28])
                    .trim_end_matches('\0')
                    .into(),
            ),
            BoomPreset => select(&NAMES, usize::from(b[33].min(4))),
            VolumeAdjustments => Setting::Equalizer {
                setting: settings::Equalizer {
                    band_hz: (&FREQUENCIES[..]).into(),
                    fraction_digits: 1,
                    min: -Go::LIMIT,
                    max: Go::LIMIT,
                },
                read_only: false,
                value: state.gains().to_vec(),
            },
            BoomPlayback => Setting::Toggle { value: b[3] != 0 },
            Volume => Setting::I32Range {
                setting: settings::Range {
                    range: 0..=31,
                    step: 1,
                },
                value: b[0].into(),
            },
            VoicePrompt => Setting::Toggle { value: b[4] != 0 },
            AutoPowerOff => select(&TIMERS, if b[5] == 0 { 0 } else { 1 + b[6] as usize }),
            BoomRefresh => Setting::Action,
            _ => return None,
        })
    }
    async fn set(&self, state: &mut Go, id: &SettingId, value: Value) -> SettingHandlerResult<()> {
        let b = &mut state.data;
        match id {
            BoomPreset => {
                b[33] = match choice(&NAMES, &value)? {
                    4 => 254,
                    v => v,
                }
            }
            VolumeAdjustments => state.apply_curve(value)?,
            BoomPlayback => state.playback = Some(value.try_as_bool()?),
            Volume => b[0] = value.try_as_i32()?.clamp(0, 31) as u8,
            VoicePrompt => b[4] = value.try_as_bool()? as u8,
            AutoPowerOff => {
                let choice = choice(&TIMERS, &value)?;
                b[5] = u8::from(choice != 0);
                if choice != 0 {
                    b[6] = choice - 1;
                }
            }
            BoomRefresh => state.refresh = true,

            _ => return Err(SettingHandlerError::ReadOnly),
        }
        Ok(())
    }
}

impl Speaker for Go {
    const STATUS: Command = STATUS;
    const MEDIA_KEY: Command = Command([1, 0x91]);
    const LIMIT: i16 = 60;
    fn decode(body: &[u8]) -> device::Result<Self> {
        Self::parse(body)
    }
    fn commands(&self, before: &Self) -> Vec<packet::Outbound> {
        self.writes(before)
    }
    fn refresh(&self) -> bool {
        self.refresh
    }

    fn playing(&self) -> bool {
        self.data[3] != 0
    }
    fn playback_request(&self) -> Option<bool> {
        self.playback
    }
    fn applied_demo(&self) -> Self {
        let mut next = self.clone();
        next.refresh = false;

        if let Some(play) = next.playback.take() {
            next.data[3] = play as u8;
        }
        next
    }
    fn is_custom(&self) -> bool {
        self.data[33] == 254
    }
    fn gains(&self) -> [i16; 9] {
        let bands = bands(&self.data);
        std::array::from_fn(|i| i16::from(bands[i][0]) - 120)
    }
    fn set_gains(&mut self, gains: [i16; 9]) {
        self.data[33] = 254;
        for (band, gain) in bands_mut(&mut self.data).iter_mut().zip(gains) {
            band[0] = (gain + 120) as u8;
        }
    }
}

soundcore_device!(
    Go,
    async |io| { speaker::initial::<Go>(&io).await },
    async |builder| {
        let io = builder.packet_io_controller().clone();
        let profiles = CustomEqualizerProfileStore::new(
            builder.database(),
            builder.device_model(),
            builder.change_notify(),
        )
        .await;
        let modules = builder.module_collection();
        modules.setting_manager.add_handler(
            CategoryId::DeviceInformation,
            Controls(&[BatteryLevel, FirmwareVersion, SerialNumber]),
        );
        modules.setting_manager.add_handler(
            CategoryId::Miscellaneous,
            Controls(&[Volume, VoicePrompt, AutoPowerOff, BoomPlayback, BoomRefresh]),
        );
        modules.setting_manager.add_handler(
            CategoryId::Equalizer,
            Controls(&[BoomPreset, VolumeAdjustments]),
        );
        modules
            .setting_manager
            .add_handler(CategoryId::Equalizer, Curves(profiles));
        modules.status_reader = Some(Box::new(speaker::Status));
        modules.state_modifiers.push(Box::new(Write(io)));
    },
    {
        HashMap::from([(
            STATUS,
            packet::Inbound::new(STATUS, Go::demo().data.to_vec()),
        )])
    },
    CONFIG,
);

#[cfg(test)]
mod tests {
    use std::{sync::Arc, time::Duration};
    #[test]
    fn curve_roundtrip_and_validation() {
        let mut state = Go::demo();
        let limit = Go::LIMIT;
        let curve = [-limit, -1, 0, 1, limit, 2, 3, 4, 5];
        state.apply_curve(curve.to_vec().into()).unwrap();
        assert_eq!(state.gains(), curve);
        assert!(state.is_custom());
        let before = state.clone();
        assert!(state.apply_curve(vec![limit + 1; 9].into()).is_err());
        assert!(state.apply_curve(vec![0i16; 8].into()).is_err());
        assert_eq!(before, state);
    }
    use super::*;
    #[tokio::test]
    async fn publishes_device_changes() {
        use crate::{devices::DeviceModel, storage::OpenSCQ30Database};
        let db = Arc::new(OpenSCQ30Database::new_in_memory().await.unwrap());
        let registry = DeviceModel::SoundcoreA31B1
            .demo_device_registry(db)
            .await
            .unwrap();
        let device = registry.connect(macaddr::MacAddr6::nil()).await.unwrap();
        let mut changes = device.watch_for_changes();
        tokio::task::yield_now().await;
        device
            .set_setting_values(vec![(VoicePrompt, true.into())])
            .await
            .unwrap();
        tokio::time::timeout(Duration::from_secs(2), changes.changed())
            .await
            .unwrap()
            .unwrap();
        assert_eq!(
            device.setting(&VoicePrompt),
            Some(Setting::Toggle { value: true })
        );
    }
    #[test]
    fn captured_frames() {
        let a = Go::demo();
        Go::parse(&a.data[..63]).unwrap_err();
        let mut b = a.clone();
        b.data[33] = 254;
        b.data[43] = 70;
        b.data[58] = 173;
        b.data[5] = 0;
        b.playback = Some(true);
        let p = b.writes(&a);
        assert_eq!(p.len(), 5);
        assert_eq!(p[0].command, Command([2, 0x8b]));
        assert_eq!(p[1].body, [254, 0, 8, 70, 7, 20]);
        assert_eq!(p[2].body, [254, 1, 0, 173, 7, 20]);
        assert_eq!(p[3].body, [0, 3]);
        assert_eq!(p[4].command, Command([1, 0x91]));
        b.data[34] = 255;
        Go::parse(&b.data).unwrap_err();
    }
    #[tokio::test]
    async fn timer_preserves_interval_when_off() {
        let mut b = Go::demo();
        let c = Controls(&[]);
        c.set(&mut b, &AutoPowerOff, Value::String("Off".into()))
            .await
            .unwrap();
        assert_eq!(&b.data[5..7], &[0, 3]);
        c.set(&mut b, &AutoPowerOff, Value::String("20min".into()))
            .await
            .unwrap();
        assert_eq!(&b.data[5..7], &[1, 2]);
    }
}

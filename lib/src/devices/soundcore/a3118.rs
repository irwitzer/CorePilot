//! Motion Boom A3118, verified on firmware 00.55. This is not the Motion+ format.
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

const STATUS: Command = Command([1, 6]);
const TIMERS: [&str; 4] = ["5min", "10min", "30min", "60min"];
const NAMES: [&str; 5] = ["Signature", "Voice", "Treble", "Balanced", "Custom"];
const FREQUENCIES: [u16; 9] = [80, 150, 300, 600, 1200, 2500, 5000, 9000, 13000];
const CONFIG: SoundcoreDeviceConfig = SoundcoreDeviceConfig {
    checksum_kind: packet::ChecksumKind::Suffix,
    rfcomm_service_selection_strategy: RfcommServiceSelectionStrategy::Constant(uuid!(
        "0cf12d31-fac3-4553-bd80-d6832e7b3118"
    )),
};

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Boom {
    data: [u8; 38],
    refresh: bool,
    power_off: bool,
    playback: Option<bool>,
}
fn invalid() -> device::Error {
    device::Error::from(Box::<dyn std::error::Error + Send + Sync>::from(
        "Unexpected Motion Boom status",
    ))
}
impl Boom {
    fn parse(body: &[u8]) -> device::Result<Self> {
        let data: [u8; 38] = body.try_into().map_err(|_| invalid())?;
        if data[2] > 1
            || !matches!(data[3], 0..=3 | 254)
            || data[4..13].iter().any(|&v| v > 160)
            || data[13] > 1
            || data[14] > 31
            || data[15] > 1
            || data[16] > 3
            || data[19] != b'.'
            || !data[17..22]
                .iter()
                .enumerate()
                .all(|(i, b)| i == 2 || b.is_ascii_digit())
        {
            return Err(invalid());
        }
        Ok(Self {
            data,
            refresh: false,
            power_off: false,
            playback: None,
        })
    }
    fn demo() -> Self {
        let mut data = [0; 38];
        data[0] = 3;
        data[4..13].fill(80);
        data[14] = 10;
        data[16] = 3;
        data[17..22].copy_from_slice(b"00.55");
        data[22..].copy_from_slice(b"DEMO000000000000");
        Self::parse(&data).unwrap()
    }
    fn writes(&self, before: &Self) -> Vec<packet::Outbound> {
        let mut packets = Vec::new();
        if self.data[3..13] != before.data[3..13] {
            let mut eq = vec![0; 10];
            eq[0] = self.data[3];
            if eq[0] == 254 {
                eq[1..].copy_from_slice(&self.data[4..13]);
            }
            packets.push(packet::Outbound::new(Command([1, 0x82]), eq));
        }
        for (index, cmd) in [(2, 0x8a), (14, 0x88), (15, 0x83), (16, 0x84)] {
            if self.data[index] != before.data[index] {
                packets.push(packet::Outbound::new(
                    Command([1, cmd]),
                    vec![self.data[index]],
                ));
            }
        }
        if let Some(play) = self.playback {
            packets.push(packet::Outbound::new(Self::MEDIA_KEY, vec![play as u8]));
        }
        packets
    }
}

use super::common::modules::equalizer::custom_equalizer_profile_store::CustomEqualizerProfileStore;
struct Controls(&'static [SettingId]);
#[async_trait]
impl SettingHandler<Boom> for Controls {
    fn settings(&self) -> Vec<SettingId> {
        self.0.to_vec()
    }
    fn get(&self, state: &Boom, id: &SettingId) -> Option<Setting> {
        let b = &state.data;
        Some(match id {
            BatteryLevel => info(b[0].to_string()),
            FirmwareVersion => info(String::from_utf8_lossy(&b[17..22]).into_owned()),
            SerialNumber => info(
                String::from_utf8_lossy(&b[22..])
                    .trim_end_matches('\0')
                    .into(),
            ),
            BassUp if b[3] == 254 => return None,
            BassUp => Setting::Toggle { value: b[2] != 0 },
            BoomPreset => select(&NAMES, usize::from(b[3].min(4))),
            VolumeAdjustments => Setting::Equalizer {
                setting: settings::Equalizer {
                    band_hz: (&FREQUENCIES[..]).into(),
                    fraction_digits: 1,
                    min: -Boom::LIMIT,
                    max: Boom::LIMIT,
                },
                read_only: false,
                value: state.gains().to_vec(),
            },
            BoomPlayback => Setting::Toggle { value: b[13] != 0 },
            Volume => Setting::I32Range {
                setting: settings::Range {
                    range: 0..=31,
                    step: 1,
                },
                value: b[14].into(),
            },
            VoicePrompt => Setting::Toggle { value: b[15] != 0 },
            AutoPowerOff => select(&TIMERS, b[16] as usize),
            BoomRefresh | PowerOff => Setting::Action,
            _ => return None,
        })
    }
    async fn set(
        &self,
        state: &mut Boom,
        id: &SettingId,
        value: Value,
    ) -> SettingHandlerResult<()> {
        let b = &mut state.data;
        match id {
            BassUp if b[3] != 254 => b[2] = value.try_as_bool()? as u8,
            BoomPreset => {
                b[3] = match choice(&NAMES, &value)? {
                    4 => 254,
                    v => v,
                }
            }
            VolumeAdjustments => state.apply_curve(value)?,
            BoomPlayback => state.playback = Some(value.try_as_bool()?),
            Volume => b[14] = value.try_as_i32()?.clamp(0, 31) as u8,
            VoicePrompt => b[15] = value.try_as_bool()? as u8,
            AutoPowerOff => b[16] = choice(&TIMERS, &value)?,
            BoomRefresh => state.refresh = true,
            PowerOff => state.power_off = value.try_as_bool()?,
            _ => return Err(SettingHandlerError::ReadOnly),
        }
        Ok(())
    }
}

impl Speaker for Boom {
    const STATUS: Command = STATUS;
    const MEDIA_KEY: Command = Command([1, 0x87]);
    const LIMIT: i16 = 80;
    fn decode(body: &[u8]) -> device::Result<Self> {
        Self::parse(body)
    }
    fn commands(&self, before: &Self) -> Vec<packet::Outbound> {
        self.writes(before)
    }
    fn refresh(&self) -> bool {
        self.refresh
    }
    fn power_off(&self) -> Option<packet::Outbound> {
        self.power_off
            .then(|| packet::Outbound::new(Command([1, 0x89]), vec![]))
    }
    fn playing(&self) -> bool {
        self.data[13] != 0
    }
    fn playback_request(&self) -> Option<bool> {
        self.playback
    }
    fn applied_demo(&self) -> Self {
        let mut next = self.clone();
        next.refresh = false;
        next.power_off = false;
        if let Some(play) = next.playback.take() {
            next.data[13] = play as u8;
        }
        next
    }
    fn is_custom(&self) -> bool {
        self.data[3] == 254
    }
    fn gains(&self) -> [i16; 9] {
        std::array::from_fn(|i| i16::from(self.data[4 + i]) - 80)
    }
    fn set_gains(&mut self, gains: [i16; 9]) {
        self.data[3] = 254;
        for (i, gain) in gains.into_iter().enumerate() {
            self.data[4 + i] = (gain + 80) as u8;
        }
    }
}

soundcore_device!(
    Boom,
    async |io| { speaker::initial::<Boom>(&io).await },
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
            Controls(&[
                Volume,
                VoicePrompt,
                AutoPowerOff,
                BoomPlayback,
                BoomRefresh,
                PowerOff,
            ]),
        );
        modules.setting_manager.add_handler(
            CategoryId::Equalizer,
            Controls(&[BoomPreset, VolumeAdjustments, BassUp]),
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
            packet::Inbound::new(STATUS, Boom::demo().data.to_vec()),
        )])
    },
    CONFIG,
);

#[cfg(test)]
mod tests {
    use std::{sync::Arc, time::Duration};
    #[test]
    fn curve_roundtrip_and_validation() {
        let mut state = Boom::demo();
        let limit = Boom::LIMIT;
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
        let registry = DeviceModel::SoundcoreA3118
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
    #[tokio::test(start_paused = true)]
    async fn stale_playback_status_does_not_invert_the_requested_state() {
        use crate::{
            api::connection::test_stub::StubRfcommConnection,
            devices::soundcore::common::{
                packet::PacketIOController, state_modifier::StateModifier,
            },
        };

        // This transport deliberately returns the same serial as the simulator.
        // Another source starts playing between rendering the UI and tapping Play.
        let (connection, sender, mut writes) = StubRfcommConnection::new();
        let (io, _events) =
            PacketIOController::new(Arc::new(connection), packet::ChecksumKind::Suffix)
                .await
                .unwrap();
        let writer = Write(Arc::new(io));
        let mut before = Boom::demo();
        before.data[13] = 0;
        let mut target = before.clone();
        target.playback = Some(true);
        let mut current = before.clone();
        current.data[13] = 1;
        let (tx, _) = tokio::sync::watch::channel(before);
        let responder = async {
            let query = writes.recv().await.unwrap();
            assert_eq!(
                query,
                packet::Outbound::new(STATUS, vec![]).bytes_with_checksum()
            );
            let status = packet::Inbound::new(STATUS, current.data.to_vec());
            sender.send(status.bytes_with_checksum()).await.unwrap();
        };
        let (result, ()) = tokio::join!(writer.move_to_state(&tx, &target), responder);
        result.unwrap();
        assert_eq!(*tx.borrow(), current);
        assert!(writes.try_recv().is_err(), "unexpected playback toggle");
    }

    #[test]
    fn status_and_bounds() {
        let mut b = Boom::demo().data;
        Boom::parse(&b[..37]).unwrap_err();
        assert_eq!(Boom::parse(&b).unwrap().data[16], 3);
        for (index, n) in [
            (2, 2),
            (3, 4),
            (8, 161),
            (13, 2),
            (14, 32),
            (16, 4),
            (19, 0),
        ] {
            let old = b[index];
            b[index] = n;
            Boom::parse(&b).unwrap_err();
            b[index] = old;
        }
    }
    #[tokio::test]
    async fn captured_eq_and_timer_frames() {
        let before = Boom::demo();
        let mut after = before.clone();
        let controls = Controls(&[]);
        controls
            .set(
                &mut after,
                &VolumeAdjustments,
                vec![0i16, 0, 0, -9, 0, 0, 0, 0, 0].into(),
            )
            .await
            .unwrap();
        controls
            .set(
                &mut after,
                &AutoPowerOff,
                std::borrow::Cow::Borrowed("5min").into(),
            )
            .await
            .unwrap();
        let p = after.writes(&before);
        assert_eq!(p[0].body, [254, 80, 80, 80, 71, 80, 80, 80, 80, 80]);
        assert_eq!(p[1].body, [0]);
        assert_eq!(p[1].command, Command([1, 0x84]));
        assert!(
            controls
                .set(&mut after, &BassUp, true.into())
                .await
                .is_err()
        );
    }
}

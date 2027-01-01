//! Shared operations for nine-band speakers. Each codec owns its wire layout,
//! validation and command numbers. Never infer one model's commands from another.
use super::equalizer::custom_equalizer_profile_store::CustomEqualizerProfileStore;
use crate::{
    api::{
        device,
        settings::{self, Setting, SettingId, SettingId::*, Value},
    },
    devices::soundcore::common::{
        packet::{self, Command, PacketIOController},
        settings_manager::{SettingHandler, SettingHandlerError, SettingHandlerResult},
        state_modifier::StateModifier,
    },
};
use async_trait::async_trait;
use std::{sync::Arc, time::Duration};
use tokio::sync::watch;

pub trait Speaker: Clone + Eq + Send + Sync + 'static {
    const STATUS: Command;
    const MEDIA_KEY: Command;
    const LIMIT: i16;
    fn decode(body: &[u8]) -> device::Result<Self>;
    fn commands(&self, before: &Self) -> Vec<packet::Outbound>;
    fn refresh(&self) -> bool;
    fn power_off(&self) -> Option<packet::Outbound> {
        None
    }
    fn playback_request(&self) -> Option<bool>;
    fn playing(&self) -> bool;
    fn applied_demo(&self) -> Self;
    fn is_custom(&self) -> bool;
    /// Signed tenths of a decibel in frequency order.
    fn gains(&self) -> [i16; 9];
    fn set_gains(&mut self, gains: [i16; 9]);

    fn apply_curve(&mut self, value: Value) -> SettingHandlerResult<()> {
        let gains = value.try_as_i16_array::<9>()?;
        if gains
            .iter()
            .any(|v| !(-Self::LIMIT..=Self::LIMIT).contains(v))
        {
            return Err(SettingHandlerError::MissingData);
        }
        self.set_gains(*gains);
        Ok(())
    }
}

pub struct Curves(pub CustomEqualizerProfileStore);
#[async_trait]
impl<S: Speaker> SettingHandler<S> for Curves {
    fn settings(&self) -> Vec<SettingId> {
        vec![CustomEqualizerProfile]
    }
    fn get(&self, state: &S, _: &SettingId) -> Option<Setting> {
        let profiles = self.0.subscribe();
        let profiles = profiles.borrow();
        let gains = state.gains();
        let selected = profiles
            .iter()
            .find(|(_, bands)| state.is_custom() && bands.as_slice() == gains);
        Some(Setting::ModifiableSelect {
            setting: settings::Select {
                options: profiles
                    .iter()
                    .map(|(name, _)| name.clone().into())
                    .collect(),
                localized_options: profiles.iter().map(|(name, _)| name.clone()).collect(),
            },
            value: selected.map(|(name, _)| name.clone().into()),
        })
    }
    async fn set(&self, state: &mut S, _: &SettingId, value: Value) -> SettingHandlerResult<()> {
        use settings::ModifiableSelectCommand::*;
        match value {
            Value::ModifiableSelectCommand(Add(name)) => {
                self.0
                    .upsert(name.into_owned(), state.gains().to_vec())
                    .await?;
            }
            Value::ModifiableSelectCommand(Remove(name)) => {
                self.0.delete(name.into_owned()).await?;
            }
            other => {
                let name = other.try_as_str()?;
                let bands = self
                    .0
                    .subscribe()
                    .borrow()
                    .iter()
                    .find(|(n, _)| n == name)
                    .map(|(_, b)| b.clone())
                    .ok_or(SettingHandlerError::MissingData)?;
                state.apply_curve(bands.into())?;
            }
        }
        Ok(())
    }
}

pub fn choice(names: &[&str], value: &Value) -> SettingHandlerResult<u8> {
    let v = value.try_as_str()?;
    names
        .iter()
        .position(|&s| s == v)
        .and_then(|i| i.try_into().ok())
        .ok_or(SettingHandlerError::MissingData)
}

pub fn select(names: &[&str], index: usize) -> Setting {
    Setting::Select {
        setting: settings::Select {
            options: names.iter().map(|s| s.to_string().into()).collect(),
            localized_options: names
                .iter()
                .map(|&name| match name {
                    "Signature" => crate::i18n::fl!("soundcore-signature"),
                    _ => name.to_owned(),
                })
                .collect(),
        },
        value: names[index].to_string().into(),
    }
}
pub fn info(value: String) -> Setting {
    Setting::Information {
        translated_value: value.clone(),
        value,
    }
}

async fn read<S: Speaker>(io: &PacketIOController) -> device::Result<S> {
    let reply = io
        .send_with_response(&packet::Outbound::new(S::STATUS, vec![]))
        .await?;
    S::decode(&reply.body)
}

pub async fn initial<S: Speaker>(io: &PacketIOController) -> device::Result<S> {
    // A cold RFCOMM channel may be silent during the first status query.
    match read(io).await {
        Err(device::Error::ActionTimedOut { .. }) => read(io).await,
        result => result,
    }
}

pub(crate) struct Status;

#[async_trait]
impl<S: Speaker> super::StatusReader<S> for Status {
    async fn read(
        &self,
        io: &PacketIOController,
        state: &watch::Sender<S>,
    ) -> device::Result<bool> {
        let reply = io
            .send_once_with_response(&packet::Outbound::new(S::STATUS, vec![]))
            .await?;
        let actual = S::decode(&reply.body)?;
        state.send_if_modified(|current| {
            if *current == actual {
                return false;
            }
            *current = actual;
            true
        });
        Ok(true)
    }
}

pub struct Write(pub Arc<PacketIOController>);
#[async_trait]
impl<S: Speaker> StateModifier<S> for Write {
    async fn move_to_state(&self, tx: &watch::Sender<S>, target: &S) -> device::Result<()> {
        let before = tx.borrow().clone();
        if self.0.is_demo() {
            let next = target.applied_demo();
            if next != before {
                tx.send_replace(next);
            }
            return Ok(());
        }
        // Power-off closes the transport. A second attempt would never be safe.
        if let Some(packet) = target.power_off() {
            return self.0.send_without_response(&packet).await;
        }
        let packets = target.commands(&before);
        if packets.is_empty() && !target.refresh() {
            return Ok(());
        }
        for packet in &packets {
            if packet.command == S::MEDIA_KEY {
                // Both speakers implement a toggle, even when the payload looks
                // like a boolean. Re-read just before dispatch and never retry.
                let current = read::<S>(&self.0).await?;
                if Some(current.playing()) == target.playback_request() {
                    tx.send_replace(current);
                    return Ok(());
                }
                self.0.send_without_response(packet).await?;
                tokio::time::sleep(Duration::from_millis(450)).await;
            } else if let Err(error) = self.0.send_with_response(packet).await {
                // An earlier band may have succeeded. Publish device truth on partial failure.
                if let Ok(actual) = read(&self.0).await {
                    tx.send_replace(actual);
                }
                return Err(error);
            }
        }
        let actual = read::<S>(&self.0).await?;
        if actual != before {
            tx.send_replace(actual);
        }
        Ok(())
    }
}

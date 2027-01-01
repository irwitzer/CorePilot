use async_trait::async_trait;
use macaddr::MacAddr6;
use openscq30_lib_has::MaybeHas;
use std::sync::Arc;
use tokio::sync::watch;

use crate::{
    api::device,
    devices::soundcore::common::{
        packet::{self, PacketIOController},
        state_modifier::StateModifier,
        structures::DualConnections,
    },
};

pub struct DualConnectionsStateModifier {
    packet_io: Arc<PacketIOController>,
}

impl DualConnectionsStateModifier {
    pub fn new(packet_io: Arc<PacketIOController>) -> Self {
        Self { packet_io }
    }
}

#[async_trait]
impl<StateT> StateModifier<StateT> for DualConnectionsStateModifier
where
    StateT: MaybeHas<DualConnections> + Send + Sync,
{
    async fn move_to_state(
        &self,
        state_sender: &watch::Sender<StateT>,
        target_state: &StateT,
    ) -> device::Result<()> {
        set_enabled(&self.packet_io, state_sender, target_state).await?;
        forget_removed_devices(&self.packet_io, state_sender, target_state).await?;
        set_connected_devices(&self.packet_io, state_sender, target_state).await?;
        Ok(())
    }
}

async fn set_enabled<StateT>(
    packet_io: &PacketIOController,
    state_sender: &watch::Sender<StateT>,
    target_state: &StateT,
) -> device::Result<()>
where
    StateT: MaybeHas<DualConnections> + Send + Sync,
{
    let Some(target) = target_state.maybe_get() else {
        return Ok(());
    };
    let current_is_enabled = {
        let current = state_sender.borrow();
        let Some(dual_connections) = current.maybe_get() else {
            return Ok(());
        };
        dual_connections.is_enabled
    };

    if current_is_enabled != target.is_enabled {
        packet_io
            .send_with_response(&packet::outbound::set_dual_connections_enabled(
                target.is_enabled,
            ))
            .await?;
        state_sender.send_modify(|state| {
            if let Some(dual_connections) = state.maybe_get_mut() {
                dual_connections.is_enabled = target.is_enabled;
            }
        });
    }
    Ok(())
}

async fn forget_removed_devices<StateT>(
    packet_io: &PacketIOController,
    state_sender: &watch::Sender<StateT>,
    target_state: &StateT,
) -> device::Result<()>
where
    StateT: MaybeHas<DualConnections> + Send + Sync,
{
    let Some(target_dual_connections) = target_state.maybe_get() else {
        return Ok(());
    };
    let disconnected_mac_addresses = {
        let current_state = state_sender.borrow();
        let Some(dual_connections) = current_state.maybe_get() else {
            return Ok(());
        };
        if !dual_connections.is_enabled {
            return Ok(());
        }
        dual_connections
            .devices
            .iter()
            .filter(|d| !d.is_connected)
            .map(|d| d.mac_address)
            .collect::<Vec<_>>()
    };
    for mac_address in disconnected_mac_addresses {
        if !target_dual_connections
            .devices
            .iter()
            .any(|d| d.mac_address == mac_address)
        {
            packet_io
                .send_with_response(&packet::outbound::dual_connections_forget(mac_address))
                .await?;
            state_sender.send_modify(|state| {
                // find the index again to avoid race conditions where someone else shifts the positions around
                if let Some(dual_connections) = state.maybe_get_mut()
                    && let Some(position) = dual_connections
                        .devices
                        .iter()
                        .position(|d| d.mac_address == mac_address)
                {
                    dual_connections.devices.remove(position);
                }
            });
        }
    }

    Ok(())
}

async fn set_connected_devices<StateT>(
    packet_io: &PacketIOController,
    state_sender: &watch::Sender<StateT>,
    target_state: &StateT,
) -> device::Result<()>
where
    StateT: MaybeHas<DualConnections> + Send + Sync,
{
    let Some(target) = target_state.maybe_get() else {
        return Ok(());
    };
    let target_devices = &target.devices;

    let devices = {
        let current = state_sender.borrow();
        let Some(dual_connections) = current.maybe_get() else {
            return Ok(());
        };

        if target_devices.iter().filter(|d| d.is_connected).count() > 2 {
            return Err(device::Error::other(std::io::Error::new(
                std::io::ErrorKind::InvalidInput,
                "at most two multipoint connections",
            )));
        }

        dual_connections
            .devices
            .iter()
            // avoid cloning name strings
            .map(|device| DeviceWithoutName {
                is_connected: device.is_connected,
                mac_address: device.mac_address,
            })
            .collect::<Vec<DeviceWithoutName>>()
    };

    let mut changes = devices.iter().filter(|old| {
        target_devices
            .iter()
            .any(|new| old.mac_address == new.mac_address && old.is_connected != new.is_connected)
    });
    let Some(change) = changes.next() else {
        return Ok(());
    };
    let conflict = || device::Error::other(std::io::Error::other("multipoint state changed"));
    // A replacement must be split into release and connect, with confirmation in between.
    if changes.next().is_some() {
        return Err(conflict());
    }
    let fresh = super::take_dual_connection_devices(packet_io).await?;
    if fresh.is_empty() {
        return Err(conflict());
    }
    let matches_snapshot = |list: &[super::DualConnectionsDevice]| {
        list.len() == devices.len()
            && devices.iter().all(|old| {
                list.iter()
                    .any(|d| d.mac_address == old.mac_address && d.is_connected == old.is_connected)
            })
    };
    let mut confirmed = false;
    state_sender.send_if_modified(|state| {
        let Some(dual) = state.maybe_get_mut() else {
            return false;
        };
        if !dual.is_enabled || !matches_snapshot(&dual.devices) {
            return false;
        }
        confirmed = matches_snapshot(&fresh);
        if confirmed {
            return false;
        }
        dual.devices = fresh;
        true
    });
    if !confirmed {
        return Err(conflict());
    }
    let command = if change.is_connected {
        packet::outbound::dual_connections_disconnect(change.mac_address)
    } else {
        packet::outbound::dual_connections_connect(change.mac_address)
    };
    packet_io.send_without_response(&command).await?;
    Ok(())
}

struct DeviceWithoutName {
    is_connected: bool,
    mac_address: MacAddr6,
}

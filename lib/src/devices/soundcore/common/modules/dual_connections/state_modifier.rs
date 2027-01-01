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
        if let Some(target) = target_state.maybe_get()
            && let Some(address) = target.forget
        {
            return forget_one(&self.packet_io, state_sender, target, address).await;
        }
        set_enabled(&self.packet_io, state_sender, target_state).await?;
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

fn can_forget(
    target: &DualConnections,
    live: &[super::DualConnectionsDevice],
    address: MacAddr6,
) -> bool {
    target.forget == Some(address)
        && target.is_enabled
        && target.devices.len() == live.len()
        && live
            .iter()
            .any(|d| d.mac_address == address && !d.is_connected)
        && super::valid_list(live)
        && live.iter().all(|d| target.devices.contains(d))
}

// A list diff is never an instruction to forget a peer. Verify the one explicitly
// selected address against both the latest event and a fresh, complete device reply.
async fn forget_one<StateT>(
    packet_io: &PacketIOController,
    state_sender: &watch::Sender<StateT>,
    target: &DualConnections,
    address: MacAddr6,
) -> device::Result<()>
where
    StateT: MaybeHas<DualConnections> + Send + Sync,
{
    let current_matches = || {
        state_sender
            .borrow()
            .maybe_get()
            .is_some_and(|live| live.is_enabled && can_forget(target, &live.devices, address))
    };
    let conflict = || device::Error::other(std::io::Error::other("multipoint list changed"));
    if !current_matches() {
        return Err(conflict());
    }
    let fresh = super::take_dual_connection_devices(packet_io).await?;
    if !can_forget(target, &fresh, address) || !current_matches() {
        return Err(conflict());
    }
    packet_io
        .send_once_with_response(&packet::outbound::dual_connections_forget(address))
        .await?;
    state_sender.send_if_modified(|state| {
        let Some(live) = state.maybe_get_mut() else {
            return false;
        };
        let Some(index) = live
            .devices
            .iter()
            .position(|d| d.mac_address == address && !d.is_connected)
        else {
            return false;
        };
        live.devices.remove(index);
        true
    });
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

#[cfg(test)]
mod tests {
    use super::*;
    use crate::devices::soundcore::common::packet::inbound::DualConnectionsDevicePacket;

    #[test]
    fn list_changes_are_never_removal_requests() {
        let peers = DualConnectionsDevicePacket::demo().devices;
        let address = peers[1].mac_address;
        let mut target = DualConnections::new(true, peers.clone());
        assert!(!can_forget(&target, &peers, address));
        target.devices.remove(1);
        assert!(!can_forget(&target, &peers, address));
        target.devices = peers.clone();
        target.forget = Some(address);
        assert!(can_forget(&target, &peers, address));
        assert!(!can_forget(&target, &peers, peers[2].mac_address));
        assert!(!can_forget(&target, &peers[..2], address));
        let mut changed = peers.clone();
        changed[1].is_connected = true;
        assert!(!can_forget(&target, &changed, address));
        changed[1] = peers[2].clone();
        assert!(!can_forget(&target, &changed, address));
    }
}

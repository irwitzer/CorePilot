use std::{collections::BTreeMap, sync::Arc};

use openscq30_lib_has::Has;
use strum::{EnumIter, EnumString};

use crate::{
    device,
    devices::soundcore::common::{
        modules::ModuleCollection,
        packet::{self, PacketIOController, inbound::TryToPacket},
        structures::{DualConnections, DualConnectionsDevice},
    },
    macros::enum_subset,
    settings::{CategoryId, SettingId},
};

mod packet_handler;
mod setting_handler;
mod state_modifier;

enum_subset! {
    SettingId,
    #[derive(EnumIter, EnumString)]
    enum DualConnectionsSetting {
        DualConnections,
        DualConnectionsDevices,
    }
}

impl<T> ModuleCollection<T>
where
    T: Has<DualConnections> + Clone + Send + Sync,
{
    pub fn add_dual_connections(&mut self, packet_io: Arc<PacketIOController>) {
        self.packet_handlers.set_handler(
            packet_handler::DualConnectionsDevicePacketHandler::COMMAND,
            Box::new(packet_handler::DualConnectionsDevicePacketHandler::default()),
        );
        self.setting_manager.add_handler(
            CategoryId::DualConnections,
            setting_handler::DualConnectionsSettingHandler,
        );
        self.state_modifiers
            .push(Box::new(state_modifier::DualConnectionsStateModifier::new(
                packet_io,
            )));
    }
}

// Unlike unsolicited updates, an explicit query provides a request boundary.
fn valid_list(devices: &[DualConnectionsDevice]) -> bool {
    let mut ids = std::collections::HashSet::with_capacity(devices.len());
    devices.iter().all(|peer| ids.insert(peer.mac_address))
        && devices.iter().filter(|peer| peer.is_connected).count() <= 2
}

// Collect distinct fragments in wire order, even when the last one arrives first.
#[derive(Default)]
struct InitialList {
    invalid: bool,
    total: Option<u8>,
    parts: BTreeMap<u8, Vec<DualConnectionsDevice>>,
}

impl InitialList {
    fn push(&mut self, packet: packet::inbound::DualConnectionsDevicePacket) -> bool {
        let index = packet.current_packet_index;
        if index == 0 || index > packet.total_packets {
            self.invalid = true;
            return false;
        }
        let total = *self.total.get_or_insert(packet.total_packets);
        if total != packet.total_packets {
            self.invalid = true;
            return false;
        }
        if let Some(previous) = self.parts.get(&index)
            && *previous != packet.devices
        {
            self.invalid = true;
            return false;
        }
        self.parts.insert(index, packet.devices);
        self.parts.len() < usize::from(total)
    }

    fn finish(self) -> Vec<DualConnectionsDevice> {
        if self.invalid || self.total.map(usize::from) != Some(self.parts.len()) {
            return Vec::new();
        }
        let devices = self.parts.into_values().flatten().collect::<Vec<_>>();
        if valid_list(&devices) {
            devices
        } else {
            Vec::new()
        }
    }
}

pub async fn take_dual_connection_devices(
    packet_io: &PacketIOController,
) -> device::Result<Vec<DualConnectionsDevice>> {
    let mut devices = InitialList::default();
    packet_io
        .send_with_multi_response(
            &packet::outbound::request_dual_connections_devices(),
            |packet| {
                let packet: packet::inbound::DualConnectionsDevicePacket = match packet
                    .try_to_packet()
                {
                    Ok(packet) => packet,
                    Err(err) => {
                        tracing::warn!("failed to parse dual connection device packet: {err:?}");
                        return false;
                    }
                };

                devices.push(packet)
            },
            20,
        )
        .await?;

    Ok(devices.finish())
}

#[cfg(test)]
mod tests {
    use super::*;
    use packet::inbound::DualConnectionsDevicePacket;

    #[test]
    fn partial_response_never_provides_a_free_slot() {
        let mut list = InitialList::default();
        let mut packet = DualConnectionsDevicePacket::demo();
        packet.total_packets = 2;
        packet.current_packet_index = 1;
        assert!(list.push(packet));
        assert!(list.finish().is_empty());
    }

    #[test]
    fn rejects_conflicting_fragments_and_duplicate_addresses() {
        let mut list = InitialList::default();
        let mut packet = DualConnectionsDevicePacket::demo();
        packet.total_packets = 2;
        assert!(list.push(packet.clone()));
        let mut conflicting = packet.clone();
        conflicting.devices[0].is_connected = false;
        assert!(!list.push(conflicting));
        assert!(list.finish().is_empty());

        let mut list = InitialList::default();
        assert!(list.push(packet.clone()));
        packet.current_packet_index = 2;
        assert!(!list.push(packet));
        assert!(list.finish().is_empty());
    }

    #[test]
    fn initial_list_orders_and_deduplicates_fragments() {
        let mut list = InitialList::default();
        let peers = DualConnectionsDevicePacket::demo().devices;
        let fragment = |index: u8| DualConnectionsDevicePacket {
            total_packets: 2,
            current_packet_index: index,
            devices: vec![peers[usize::from(index - 1)].clone()],
        };
        assert!(list.push(fragment(2)));
        assert!(list.push(fragment(2)));
        assert!(!list.push(fragment(1)));
        assert_eq!(list.finish(), peers[..2]);
    }
}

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
        self.status_reader = Some(Box::new(SourceStatus));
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

struct SourceStatus;

#[async_trait::async_trait]
impl<T: Has<DualConnections> + Send + Sync> super::StatusReader<T> for SourceStatus {
    async fn read(
        &self,
        io: &PacketIOController,
        state: &tokio::sync::watch::Sender<T>,
    ) -> device::Result<bool> {
        let before = state.borrow().get().clone();
        if !before.is_enabled {
            return Ok(false);
        }
        let result = tokio::time::timeout(
            std::time::Duration::from_secs(5),
            take_dual_connection_devices(io),
        )
        .await;
        let peers = result.ok().and_then(Result::ok).unwrap_or_default();
        let mut complete = false;
        state.send_if_modified(|state| {
            let dual = state.get_mut();
            // An unsolicited update during our read supersedes this snapshot.
            if !dual.is_enabled || dual.devices != before.devices {
                return false;
            }
            complete = !peers.is_empty();
            if dual.devices == peers {
                return false;
            }
            dual.devices = peers;
            true
        });
        Ok(complete)
    }
}

fn valid_list(devices: &[DualConnectionsDevice]) -> bool {
    let mut ids = std::collections::HashSet::with_capacity(devices.len());
    devices.iter().all(|peer| ids.insert(peer.mac_address))
        && devices.iter().filter(|peer| peer.is_connected).count() <= 2
}

// An explicit query has a request boundary. Collect distinct fragments in wire order.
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

    #[tokio::test(start_paused = true)]
    async fn t22_t24_read_only_source_check_requires_enabled_and_complete_reply() {
        use crate::api::connection::test_stub::StubRfcommConnection;
        use crate::devices::soundcore::common::{
            modules::StatusReader, packet::outbound::ToPacket,
        };
        use openscq30_lib_macros::Has;
        #[derive(Has)]
        struct Sources {
            dual: DualConnections,
        }
        let (connection, sender, mut writes) = StubRfcommConnection::new();
        let (io, _events) =
            PacketIOController::new(Arc::new(connection), packet::ChecksumKind::Suffix)
                .await
                .unwrap();
        let (state, _) = tokio::sync::watch::channel(Sources {
            dual: DualConnections::new(false, vec![]),
        });
        assert!(!SourceStatus.read(&io, &state).await.unwrap());
        assert!(writes.try_recv().is_err());
        state.send_modify(|s| s.dual.is_enabled = true);
        let mut reply = DualConnectionsDevicePacket::demo();
        for complete in [true, false] {
            reply.total_packets = if complete { 1 } else { 2 };
            let responder = async {
                let sent = writes.recv().await.unwrap();
                assert_eq!(
                    sent,
                    packet::outbound::request_dual_connections_devices().bytes_with_checksum()
                );
                sender
                    .send(reply.to_packet().bytes_with_checksum())
                    .await
                    .unwrap();
            };
            let (result, _) = tokio::join!(SourceStatus.read(&io, &state), responder);
            assert_eq!(result.unwrap(), complete);
            assert_eq!(
                state.borrow().dual.devices.len(),
                if complete { reply.devices.len() } else { 0 }
            );
            assert!(writes.try_recv().is_err());
        }
    }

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

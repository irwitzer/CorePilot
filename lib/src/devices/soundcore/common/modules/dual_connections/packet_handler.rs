use async_trait::async_trait;
use openscq30_lib_has::Has;
use tokio::sync::watch;

use crate::{
    api::device,
    devices::soundcore::common::{
        packet::{self, Command, inbound::TryToPacket},
        packet_manager::PacketHandler,
        structures::DualConnections,
    },
};

#[derive(Default)]
pub struct DualConnectionsDevicePacketHandler {
    pending: std::sync::Mutex<PendingList>,
}

#[derive(Default)]
struct PendingList {
    started: Option<tokio::time::Instant>,
    total: u8,
    next: u16,
    devices: Vec<super::DualConnectionsDevice>,
}

impl PendingList {
    // Live updates have no transaction ID. Start a new list at packet one and
    // invalidate until a complete set arrives within one short window.
    fn push(
        &mut self,
        packet: packet::inbound::DualConnectionsDevicePacket,
    ) -> Option<Vec<super::DualConnectionsDevice>> {
        let index = packet.current_packet_index;
        if index == 1 {
            *self = Self {
                started: Some(tokio::time::Instant::now()),
                total: packet.total_packets,
                next: 1,
                devices: Vec::new(),
            };
        }
        if index == 0
            || index > packet.total_packets
            || self.total != packet.total_packets
            || u16::from(index) != self.next
            || self
                .started
                .is_none_or(|t| t.elapsed() >= std::time::Duration::from_secs(4))
        {
            tracing::warn!(
                index,
                total = packet.total_packets,
                "incomplete multipoint update"
            );
            *self = Self::default();
            return None;
        }
        self.devices.extend(packet.devices);
        self.next += 1;
        (index == self.total)
            .then(|| std::mem::take(self).devices)
            .filter(|devices| super::valid_list(devices))
    }
}

impl DualConnectionsDevicePacketHandler {
    pub const COMMAND: Command = packet::inbound::DualConnectionsDevicePacket::COMMAND;
}

#[async_trait]
impl<T> PacketHandler<T> for DualConnectionsDevicePacketHandler
where
    T: Has<DualConnections> + Send + Sync,
{
    async fn handle_packet(
        &self,
        state: &watch::Sender<T>,
        packet: &packet::Inbound,
    ) -> device::Result<()> {
        let mut pending = self.pending.lock().unwrap();
        let reply = packet.try_to_packet().map(|packet| pending.push(packet));
        // A missing list is not a free slot. Keep no actionable snapshot between fragments.
        if reply.is_err() {
            *pending = PendingList::default();
        }
        let (devices, result) = match reply {
            Ok(devices) => (devices.unwrap_or_default(), Ok(())),
            Err(error) => (Vec::new(), Err(error.into())),
        };
        state.send_if_modified(|state| {
            let current = &mut state.get_mut().devices;
            if *current == devices {
                return false;
            }
            *current = devices;
            true
        });
        result
    }
}

#[cfg(test)]
mod tests {
    use macaddr::MacAddr6;
    use openscq30_lib_macros::Has;

    use crate::devices::soundcore::common::{
        packet::outbound::ToPacket, structures::DualConnectionsDevice,
    };

    use super::*;

    #[derive(Has)]
    struct TestState {
        dual_connections: DualConnections,
    }

    #[tokio::test(start_paused = true)]
    async fn devices_in_separate_packets() {
        let handler = DualConnectionsDevicePacketHandler::default();
        let (state_sender, state_receiver) = watch::channel(TestState {
            dual_connections: DualConnections {
                forget: None,
                is_enabled: true,
                devices: Vec::new(),
            },
        });

        let devices = vec![
            DualConnectionsDevice {
                is_connected: true,
                mac_address: MacAddr6::new(0, 0, 0, 0, 0, 0),
                name: "First Device".to_string(),
            },
            DualConnectionsDevice {
                is_connected: false,
                mac_address: MacAddr6::new(0, 0, 0, 0, 0, 1),
                name: "Second Device".to_string(),
            },
            DualConnectionsDevice {
                is_connected: true,
                mac_address: MacAddr6::new(0, 0, 0, 0, 0, 2),
                name: "Third Device".to_string(),
            },
        ];

        for (i, device) in devices.iter().cloned().enumerate() {
            assert!(!state_receiver.has_changed().unwrap());
            handler
                .handle_packet(
                    &state_sender,
                    &packet::inbound::DualConnectionsDevicePacket {
                        total_packets: devices.len() as u8,
                        current_packet_index: (i + 1) as u8,
                        devices: vec![device],
                    }
                    .to_packet(),
                )
                .await
                .expect(&format!("handle packet {i}"));
        }

        let state = state_receiver.borrow();
        assert_eq!(
            state.dual_connections,
            DualConnections {
                forget: None,
                is_enabled: true,
                devices: devices.into_iter().collect(),
            }
        )
    }

    #[tokio::test(start_paused = true)]
    async fn devices_in_one_packet() {
        let handler = DualConnectionsDevicePacketHandler::default();
        let (state_sender, state_receiver) = watch::channel(TestState {
            dual_connections: DualConnections {
                forget: None,
                is_enabled: true,
                devices: Vec::new(),
            },
        });

        let devices = vec![
            DualConnectionsDevice {
                is_connected: true,
                mac_address: MacAddr6::new(0, 0, 0, 0, 0, 0),
                name: "First Device".to_string(),
            },
            DualConnectionsDevice {
                is_connected: false,
                mac_address: MacAddr6::new(0, 0, 0, 0, 0, 1),
                name: "Second Device".to_string(),
            },
            DualConnectionsDevice {
                is_connected: true,
                mac_address: MacAddr6::new(0, 0, 0, 0, 0, 2),
                name: "Third Device".to_string(),
            },
        ];

        handler
            .handle_packet(
                &state_sender,
                &packet::inbound::DualConnectionsDevicePacket {
                    total_packets: 1,
                    current_packet_index: 1,
                    devices: devices.to_owned(),
                }
                .to_packet(),
            )
            .await
            .unwrap();

        let state = state_receiver.borrow();
        assert_eq!(
            state.dual_connections,
            DualConnections {
                forget: None,
                is_enabled: true,
                devices: devices.into_iter().collect(),
            }
        )
    }

    #[tokio::test(start_paused = true)]
    async fn stale_list_is_unavailable_during_partial_updates_and_after_deadline() {
        let handler = DualConnectionsDevicePacketHandler::default();
        let peer_list = packet::inbound::DualConnectionsDevicePacket::demo();
        let (state, _) = watch::channel(TestState {
            dual_connections: DualConnections::new(true, peer_list.devices.clone()),
        });
        let mut part = peer_list.clone();
        part.total_packets = 2;
        part.devices.truncate(1);
        handler
            .handle_packet(&state, &part.to_packet())
            .await
            .unwrap();
        assert!(state.borrow().dual_connections.devices.is_empty());
        tokio::time::advance(std::time::Duration::from_secs(5)).await;
        part.current_packet_index = 2;
        part.devices = peer_list.devices[1..].to_vec();
        handler
            .handle_packet(&state, &part.to_packet())
            .await
            .unwrap();
        assert!(state.borrow().dual_connections.devices.is_empty());
        handler
            .handle_packet(&state, &peer_list.to_packet())
            .await
            .unwrap();
        assert_eq!(state.borrow().dual_connections.devices, peer_list.devices);
    }

    #[test]
    fn incomplete_update_recovers_at_next_list() {
        let mut pending = PendingList::default();
        let fragment = |index| packet::inbound::DualConnectionsDevicePacket {
            total_packets: 3,
            current_packet_index: index,
            devices: Vec::new(),
        };
        assert!(pending.push(fragment(1)).is_none());
        assert!(pending.push(fragment(3)).is_none());
        assert!(pending.push(fragment(0)).is_none());
        let complete = packet::inbound::DualConnectionsDevicePacket::demo();
        assert_eq!(pending.push(complete.clone()), Some(complete.devices));
    }
}

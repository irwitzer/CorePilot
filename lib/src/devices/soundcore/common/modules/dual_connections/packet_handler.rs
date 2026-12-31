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
    total: u8,
    next: u16,
    devices: Vec<super::DualConnectionsDevice>,
}

impl PendingList {
    // Live updates have no transaction ID. Start a new list at packet one and
    // retain the previous complete list if a fragment is missing or repeated.
    fn push(
        &mut self,
        packet: packet::inbound::DualConnectionsDevicePacket,
    ) -> Option<Vec<super::DualConnectionsDevice>> {
        let index = packet.current_packet_index;
        if index == 1 {
            *self = Self {
                total: packet.total_packets,
                next: 1,
                devices: Vec::new(),
            };
        }
        if index == 0
            || index > packet.total_packets
            || self.total != packet.total_packets
            || u16::from(index) != self.next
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
        (index == self.total).then(|| std::mem::take(self).devices)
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
        let packet: packet::inbound::DualConnectionsDevicePacket = packet.try_to_packet()?;
        let completed = self.pending.lock().unwrap().push(packet);
        if let Some(devices) = completed {
            state.send_if_modified(|state| {
                let current = &mut state.get_mut().devices;
                if *current == devices {
                    return false;
                }
                *current = devices;
                true
            });
        }
        Ok(())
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
                is_enabled: true,
                devices: devices.into_iter().collect(),
            }
        )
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

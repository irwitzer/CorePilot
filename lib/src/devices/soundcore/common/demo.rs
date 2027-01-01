use std::{
    collections::{HashMap, HashSet},
    panic::Location,
    sync::{Arc, Mutex},
};

use async_trait::async_trait;
use macaddr::MacAddr6;
use nom_language::error::VerboseError;
use openscq30_i18n::Translate;
use tokio::sync::{mpsc, watch};

use crate::{
    api::connection::{
        self, ConnectionDescriptor, ConnectionStatus, RfcommBackend, RfcommConnection,
    },
    connection::RfcommServiceSelectionStrategy,
    devices::{
        DeviceModel,
        soundcore::common::{device::SoundcoreDeviceConfig, packet},
    },
};

use super::packet::{
    Command,
    inbound::{DualConnectionsDevicePacket, TryToPacket},
    outbound::ToPacket,
};

pub struct DemoConnectionRegistry {
    model: DeviceModel,
    packet_responses: HashMap<Command, packet::Inbound>,
    config: SoundcoreDeviceConfig,
}

impl DemoConnectionRegistry {
    pub fn new(
        model: DeviceModel,
        packet_responses: HashMap<Command, packet::Inbound>,
        config: SoundcoreDeviceConfig,
    ) -> Self {
        Self {
            model,
            packet_responses,
            config,
        }
    }
}

#[async_trait]
impl RfcommBackend for DemoConnectionRegistry {
    async fn devices(&self) -> connection::Result<HashSet<ConnectionDescriptor>> {
        Ok(HashSet::from([ConnectionDescriptor {
            name: self.model.translate().clone(),
            mac_address: self.model.demo_mac_address(),
        }]))
    }

    async fn connect(
        &self,
        _mac_address: MacAddr6,
        _select_uuid: RfcommServiceSelectionStrategy,
    ) -> connection::Result<Arc<dyn RfcommConnection + Send + Sync>> {
        Ok(Arc::new(DemoConnection::new(
            self.packet_responses.to_owned(),
            self.config,
        )))
    }
}

pub struct DemoConnection {
    _connection_status_sender: watch::Sender<ConnectionStatus>,
    peers: Mutex<Option<DualConnectionsDevicePacket>>,
    packet_sender: mpsc::Sender<Vec<u8>>,
    packet_receiver: Mutex<Option<mpsc::Receiver<Vec<u8>>>>,
    packet_responses: HashMap<Command, packet::Inbound>,
    config: SoundcoreDeviceConfig,
}

impl DemoConnection {
    pub fn new(
        packet_responses: HashMap<Command, packet::Inbound>,
        config: SoundcoreDeviceConfig,
    ) -> Self {
        let (connection_status_sender, _) = watch::channel(ConnectionStatus::Connected);
        let (packet_sender, packet_receiver) = mpsc::channel(10);
        Self {
            _connection_status_sender: connection_status_sender,
            peers: Mutex::new(
                packet_responses
                    .get(&DualConnectionsDevicePacket::COMMAND)
                    .and_then(|packet| packet.try_to_packet().ok()),
            ),
            packet_sender,
            packet_receiver: Mutex::new(Some(packet_receiver)),
            packet_responses,
            config,
        }
    }
}

#[async_trait]
impl RfcommConnection for DemoConnection {
    fn is_demo(&self) -> bool {
        true
    }

    async fn write(&self, data: &[u8]) -> connection::Result<()> {
        if data.len() < 7 {
            tracing::error!("packet should always contain direction and command: {data:?}");
            return Err(connection::Error::WriteError {
                source: None,
                location: Location::caller(),
            });
        }
        tracing::debug!("writing packet {data:?}");

        let (_remainder, packet) =
            packet::Outbound::take::<VerboseError<_>>(self.config.checksum_kind)(data)
                .expect("we should never send invalid packets");

        let response = self
            .peers
            .lock()
            .unwrap()
            .as_mut()
            .and_then(|peers| demo_peer_response(peers, &packet))
            .or_else(|| self.packet_responses.get(&packet.command).cloned())
            .unwrap_or_else(|| packet.ack());
        self.packet_sender
            .send(response.bytes(self.config.checksum_kind))
            .await
            .map_err(|_| connection::Error::WriteError {
                source: None,
                location: Location::caller(),
            })
    }

    fn read_channel(&self) -> mpsc::Receiver<Vec<u8>> {
        self.packet_receiver
            .lock()
            .unwrap()
            .take()
            .expect("one reader per demo connection")
    }

    fn connection_status(&self) -> watch::Receiver<ConnectionStatus> {
        self._connection_status_sender.subscribe()
    }
}

// Model asynchronous device-list notifications without touching a Bluetooth adapter.
fn demo_peer_response(
    peers: &mut DualConnectionsDevicePacket,
    request: &packet::Outbound,
) -> Option<packet::Inbound> {
    match request.command.0 {
        [0x0b, 0x01] => Some(peers.to_packet()),
        [0x0b, action @ 0x81..=0x83] => {
            let index = peers
                .devices
                .iter()
                .position(|d| d.mac_address.as_bytes() == request.body.as_slice())?;
            if action == 0x83 {
                peers.devices.remove(index);
                return Some(request.ack());
            }
            if action == 0x81 || peers.devices.iter().filter(|d| d.is_connected).count() < 2 {
                peers.devices[index].is_connected = action == 0x82;
            }
            Some(peers.to_packet())
        }
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn switch_keeps_phone_and_limits_active_peers() {
        let mut peers = DualConnectionsDevicePacket::demo();
        peers.devices[1].is_connected = true;
        let tablet = peers.devices[1].mac_address;
        let pc = peers.devices[2].mac_address;
        let connect = packet::outbound::dual_connections_connect(pc);
        demo_peer_response(&mut peers, &connect);
        assert!(!peers.devices[2].is_connected);
        demo_peer_response(
            &mut peers,
            &packet::outbound::dual_connections_disconnect(tablet),
        );
        let reply = demo_peer_response(&mut peers, &connect).unwrap();
        assert_eq!(reply, peers.to_packet());
        assert_eq!(
            peers
                .devices
                .iter()
                .map(|p| p.is_connected)
                .collect::<Vec<_>>(),
            [true, false, true]
        );
    }
}

//! Sport X20. 1089 acknowledges with an empty body. Only 1009 reports the
//! actual left/right/case flags. Never enable the case or retry a start.
use super::packet::{Command, Outbound, PacketIOController};
use tokio::time::{Duration, Instant, sleep_until, timeout};

fn write(flags: [u8; 3]) -> Outbound {
    Outbound::new(Command([0x10, 0x89]), flags.to_vec())
}

async fn matches(io: &PacketIOController, flags: [u8; 3]) -> bool {
    let query = Outbound::new(Command([0x10, 0x09]), vec![]);
    io.send_once_with_response(&query)
        .await
        .is_ok_and(|reply| reply.body == flags)
}

pub(super) async fn pulse(io: &PacketIOController, right: bool) -> bool {
    let off = [0; 3];
    if !matches(io, off).await {
        return false;
    }
    let side = if right { [0, 1, 0] } else { [1, 0, 0] };
    let deadline = Instant::now() + Duration::from_secs(1);
    let started = timeout(Duration::from_millis(800), async {
        if io.send_without_response(&write(side)).await.is_err() {
            return false;
        }
        tokio::time::sleep(Duration::from_millis(250)).await;
        matches(io, side).await
    })
    .await
    .unwrap_or(false);
    if started {
        sleep_until(deadline).await;
    }
    // A lost start reply can still mean that an earbud is sounding.
    for _ in 0..3 {
        let _ = io.send_without_response(&write(off)).await;
        tokio::time::sleep(Duration::from_millis(100)).await;
        if timeout(Duration::from_millis(550), matches(io, off))
            .await
            .unwrap_or(false)
        {
            return started;
        }
    }
    false
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{
        api::connection::test_stub::StubRfcommConnection,
        devices::soundcore::common::packet::{ChecksumKind, Inbound},
    };
    use std::sync::Arc;

    #[tokio::test(start_paused = true)]
    async fn confirms_each_side_and_stops_even_on_missing_reply() {
        for (right, missing) in [(true, false), (false, false), (false, true)] {
            let (connection, sender, mut writes) = StubRfcommConnection::new();
            let (io, _events) = PacketIOController::new(Arc::new(connection), ChecksumKind::Suffix)
                .await
                .unwrap();
            let side = if right { [0, 1, 0] } else { [1, 0, 0] };
            let query = Outbound::new(Command([0x10, 0x09]), vec![]);
            let responder = async {
                for (i, p) in [
                    query.clone(),
                    write(side),
                    query.clone(),
                    write([0; 3]),
                    query,
                ]
                .iter()
                .enumerate()
                {
                    assert_eq!(writes.recv().await.unwrap(), p.bytes_with_checksum());
                    if i == 0 || i == 4 || (i == 2 && !missing) {
                        let flags = if i == 2 { side } else { [0; 3] };
                        sender
                            .send(Inbound::new(p.command, flags.to_vec()).bytes_with_checksum())
                            .await
                            .unwrap();
                    }
                }
            };
            let (ok, _) = tokio::join!(pulse(&io, right), responder);
            assert_eq!(ok, !missing);
            assert!(writes.try_recv().is_err());
        }
    }
}

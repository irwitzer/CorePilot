//! Fragmentation and cross-profile checks using the shipping decoder and synthetic payloads.
use super::{
    modules::speaker::Speaker,
    packet::{Command, Inbound},
};
use crate::devices::soundcore::{a31b1::Go, a3118::Boom};
use nom_language::error::VerboseError;

fn fixture(select: bool) -> Inbound {
    if select {
        let mut body = vec![0; 64];
        body[0] = 9;
        body[7..12].copy_from_slice(b"4.3.6");
        body[34..61].fill(120);
        Inbound::new(Command([1, 1]), body)
    } else {
        let mut body = vec![0; 38];
        body[14] = 7;
        body[17..22].copy_from_slice(b"00.55");
        Inbound::new(Command([1, 6]), body)
    }
}

#[test]
fn t10_t12_fragments_events_and_combined_frames() {
    let reply = fixture(false);
    let frame = reply.bytes_with_checksum();
    for split in 0..frame.len() {
        assert!(matches!(
            Inbound::take_with_checksum::<VerboseError<_>>(&frame[..split]),
            Err(nom::Err::Incomplete(_))
        ));
    }
    let event = Inbound::new(Command([1, 9]), vec![1]);
    let input = [event.bytes_with_checksum(), frame].concat();
    let (tail, first) = Inbound::take_with_checksum::<VerboseError<_>>(&input).unwrap();
    assert_eq!(first, event);
    assert_ne!(first.command, Boom::STATUS);
    let (tail, second) = Inbound::take_with_checksum::<VerboseError<_>>(tail).unwrap();
    assert!(tail.is_empty());
    assert_eq!(second, reply);
}

#[test]
fn t11_t16_t17_strict_speaker_variants() {
    for select in [true, false] {
        let reply = fixture(select);
        let mut bytes = reply.bytes_with_checksum();
        assert_eq!(bytes.len(), if select { 74 } else { 48 });
        let (_, parsed) = Inbound::take_with_checksum::<VerboseError<_>>(&bytes).unwrap();
        assert_eq!(
            parsed.command,
            if select { Go::STATUS } else { Boom::STATUS }
        );
        assert_eq!(Boom::decode(&parsed.body).is_ok(), !select);
        assert_eq!(Go::decode(&parsed.body).is_ok(), select);
        assert_eq!(
            parsed.body[if select { 0 } else { 14 }],
            if select { 9 } else { 7 }
        );
        let short = &parsed.body[1..];
        assert!(Boom::decode(short).is_err() && Go::decode(short).is_err());
        bytes[10] ^= 0x10;
        assert!(Inbound::take_with_checksum::<VerboseError<_>>(&bytes).is_err());
    }
}

#[tokio::test(start_paused = true)]
async fn t16_t17_live_reader_requests_exactly_one_frame_and_never_writes_settings() {
    use super::{
        modules::{StatusReader, speaker::Status},
        packet::{ChecksumKind, Outbound, PacketIOController},
    };
    use crate::api::connection::test_stub::StubRfcommConnection;
    use std::sync::Arc;
    async fn check<S: Speaker>(frame: Inbound) {
        let (connection, sender, mut writes) = StubRfcommConnection::new();
        let (io, _events) = PacketIOController::new(Arc::new(connection), ChecksumKind::Suffix)
            .await
            .unwrap();
        let (state, _) = tokio::sync::watch::channel(S::decode(&frame.body).unwrap());
        let responder = async {
            let sent = writes.recv().await.unwrap();
            assert_eq!(
                sent,
                Outbound::new(frame.command, vec![]).bytes_with_checksum()
            );
            sender.send(frame.bytes_with_checksum()).await.unwrap();
        };
        let (result, _) = tokio::join!(Status.read(&io, &state), responder);
        assert!(result.unwrap());
        assert!(writes.try_recv().is_err());
    }
    check::<Boom>(fixture(false)).await;
    check::<Go>(fixture(true)).await;
}

//! Sport X20. 1089 acknowledges with an empty body. Only 1009 reports the
//! actual left/right/case flags. Never enable the case or retry a start.
use super::packet::{Command, Outbound, PacketIOController};
use crate::connection::ConnectionStatus;
use std::sync::Arc;
use tokio::{
    sync::{OwnedMutexGuard, oneshot, watch},
    time::{Duration, sleep, timeout},
};

const OFF: [u8; 3] = [0; 3];

fn write(flags: [u8; 3]) -> Outbound {
    Outbound::new(Command([0x10, 0x89]), flags.to_vec())
}

async fn matches(io: &PacketIOController, flags: [u8; 3]) -> bool {
    let query = Outbound::new(Command([0x10, 0x09]), vec![]);
    io.send_once_with_response(&query)
        .await
        .is_ok_and(|reply| reply.body == flags)
}

pub(super) async fn run(
    io: Arc<PacketIOController>,
    guard: OwnedMutexGuard<()>,
    right: bool,
    mut stop: watch::Receiver<bool>,
    active: watch::Sender<bool>,
) -> Option<bool> {
    // Dropping the caller signals the worker, but cannot cancel its stop sequence.
    let (_owner, dropped) = oneshot::channel::<()>();
    tokio::spawn(async move {
        let _guard = guard;
        let mut link = io.connection_status();
        let cancelled = async {
            tokio::select! {
                _ = dropped => (),
                _ = stop.wait_for(|requested| *requested) => (),
                _ = link.wait_for(|s| *s != ConnectionStatus::Connected) => (),
            }
        };
        tokio::pin!(cancelled);
        tokio::select! {
            biased;
            _ = &mut cancelled => return Some(false),
            idle = matches(&io, OFF) => if !idle { return Some(false); },
        }
        let side = if right { [0, 1, 0] } else { [1, 0, 0] };
        // Finish the single write in order before stopping, even on a very fast tap.
        let sent = matches!(
            timeout(
                Duration::from_millis(800),
                io.send_without_response(&write(side))
            )
            .await,
            Ok(Ok(()))
        );
        let mut ok = sent;
        if sent {
            let verify = async {
                sleep(Duration::from_millis(250)).await;
                matches(&io, side).await
            };
            tokio::select! {
                biased;
                _ = &mut cancelled => (),
                result = timeout(Duration::from_millis(800), verify) => {
                    ok = result.unwrap_or(false);
                    if ok {
                        active.send_replace(true);
                        cancelled.await;
                    }
                }
            }
        }
        // An uncertain start may still be audible. Only a fresh OFF report confirms stop.
        for _ in 0..3 {
            let _ = timeout(
                Duration::from_millis(500),
                io.send_without_response(&write(OFF)),
            )
            .await;
            sleep(Duration::from_millis(100)).await;
            if timeout(Duration::from_millis(550), matches(&io, OFF))
                .await
                .unwrap_or(false)
                && *io.connection_status().borrow() == ConnectionStatus::Connected
            {
                return Some(ok);
            }
        }
        None
    })
    .await
    .unwrap_or(None)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{
        api::connection::test_stub::StubRfcommConnection,
        devices::soundcore::common::packet::{ChecksumKind, Inbound},
    };
    use tokio::{
        sync::{Mutex, mpsc},
        task::JoinHandle,
        time::advance,
    };

    struct Fixture {
        connection: Arc<StubRfcommConnection>,
        replies: mpsc::Sender<Vec<u8>>,
        writes: mpsc::Receiver<Vec<u8>>,
        stop: watch::Sender<bool>,
        active: watch::Receiver<bool>,
        worker: JoinHandle<Option<bool>>,
        guard: Arc<Mutex<()>>,
    }

    impl Fixture {
        async fn new(right: bool) -> Self {
            let (connection, replies, writes) = StubRfcommConnection::new();
            let connection = Arc::new(connection);
            let (io, _events) = PacketIOController::new(connection.clone(), ChecksumKind::Suffix)
                .await
                .unwrap();
            let guard = Arc::new(Mutex::new(()));
            let (stop, requested) = watch::channel(false);
            let (activated, active) = watch::channel(false);
            let worker = tokio::spawn(run(
                Arc::new(io),
                guard.clone().try_lock_owned().unwrap(),
                right,
                requested,
                activated,
            ));
            Self {
                connection,
                replies,
                writes,
                stop,
                active,
                worker,
                guard,
            }
        }
        async fn expect(&mut self, packet: Outbound) {
            assert_eq!(
                self.writes.recv().await.unwrap(),
                packet.bytes_with_checksum()
            );
        }
        async fn status(&mut self, reply: Option<[u8; 3]>) {
            let command = Command([0x10, 0x09]);
            self.expect(Outbound::new(command, vec![])).await;
            if let Some(flags) = reply {
                self.replies
                    .send(Inbound::new(command, flags.to_vec()).bytes_with_checksum())
                    .await
                    .unwrap();
            }
        }
        async fn begin(&mut self, flags: [u8; 3]) {
            self.status(Some(OFF)).await;
            self.expect(write(flags)).await;
        }
        async fn end(&mut self, reply: Option<[u8; 3]>) {
            self.expect(write(OFF)).await;
            self.status(reply).await;
        }
    }

    #[tokio::test(start_paused = true)]
    async fn one_write_per_side_until_verified_manual_stop() {
        for (right, flags) in [(false, [1, 0, 0]), (true, [0, 1, 0])] {
            let mut f = Fixture::new(right).await;
            f.begin(flags).await;
            f.status(Some(flags)).await;
            f.active.changed().await.unwrap();
            assert!(*f.active.borrow());
            for seconds in [1, 10, 60] {
                advance(Duration::from_secs(seconds)).await;
                tokio::task::yield_now().await;
                assert!(f.writes.try_recv().is_err());
                assert!(f.guard.try_lock().is_err());
            }
            f.stop.send_replace(true);
            f.end(Some(OFF)).await;
            assert_eq!(f.worker.await.unwrap(), Some(true));
            assert!(f.writes.try_recv().is_err());
        }
    }

    #[tokio::test(start_paused = true)]
    async fn unknown_or_foreign_session_is_untouched() {
        for status in [None, Some([0, 1, 0]), Some([1, 0, 0]), Some([0, 0, 1])] {
            let mut f = Fixture::new(false).await;
            f.status(status).await;
            assert_eq!(f.worker.await.unwrap(), Some(false));
            assert!(f.writes.try_recv().is_err());
        }
    }

    #[tokio::test(start_paused = true)]
    async fn stop_before_idle_reply_never_starts() {
        let mut f = Fixture::new(false).await;
        f.status(None).await;
        f.stop.send_replace(true);
        assert_eq!(f.worker.await.unwrap(), Some(false));
        assert!(f.writes.try_recv().is_err());
    }

    #[tokio::test(start_paused = true)]
    async fn stop_during_activation_preempts_verification() {
        let mut f = Fixture::new(true).await;
        f.begin([0, 1, 0]).await;
        f.stop.send_replace(true);
        f.end(Some(OFF)).await;
        assert_eq!(f.worker.await.unwrap(), Some(true));
        assert!(!*f.active.borrow());
        assert!(f.writes.try_recv().is_err());
    }

    #[tokio::test(start_paused = true)]
    async fn uncertain_start_is_stopped_and_never_retried() {
        for status in [None, Some(OFF), Some([0, 1, 0])] {
            let mut f = Fixture::new(false).await;
            f.begin([1, 0, 0]).await;
            f.status(status).await;
            f.end(Some(OFF)).await;
            assert_eq!(f.worker.await.unwrap(), Some(false));
            assert!(!*f.active.borrow());
            assert!(f.writes.try_recv().is_err());
        }
    }

    #[tokio::test(start_paused = true)]
    async fn unconfirmed_stop_is_bounded() {
        let mut f = Fixture::new(true).await;
        f.begin([0, 1, 0]).await;
        f.status(Some([0, 1, 0])).await;
        f.active.changed().await.unwrap();
        f.stop.send_replace(true);
        for status in [None, Some([0, 1, 0]), None] {
            f.end(status).await;
        }
        assert_eq!(f.worker.await.unwrap(), None);
        assert!(f.writes.try_recv().is_err());
    }

    #[tokio::test(start_paused = true)]
    async fn caller_cancellation_keeps_stop_alive_and_holds_lock() {
        let mut f = Fixture::new(false).await;
        f.begin([1, 0, 0]).await;
        f.status(Some([1, 0, 0])).await;
        f.active.changed().await.unwrap();
        f.worker.abort();
        f.end(None).await;
        assert!(f.guard.try_lock().is_err());
        f.end(Some(OFF)).await;
        let _guard = f.guard.lock().await;
        assert!(f.writes.try_recv().is_err());
    }

    #[tokio::test(start_paused = true)]
    async fn link_loss_attempts_cleanup_without_claiming_success() {
        let mut f = Fixture::new(false).await;
        f.begin([1, 0, 0]).await;
        f.status(Some([1, 0, 0])).await;
        f.active.changed().await.unwrap();
        f.connection.disconnect();
        // Even a delayed OFF report cannot establish the state of a disconnected pair.
        for reply in [Some(OFF), None, None] {
            f.end(reply).await;
        }
        assert_eq!(f.worker.await.unwrap(), None);
        assert!(f.writes.try_recv().is_err());
    }
}

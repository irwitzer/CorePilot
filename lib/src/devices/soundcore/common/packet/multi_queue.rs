use std::{
    collections::{HashMap, VecDeque},
    hash::Hash,
    sync::{Arc, Mutex},
};
use tokio::sync::{Notify, oneshot};

struct Entry<V> {
    ready: Arc<Notify>,
    reply: oneshot::Sender<V>,
}

/// FIFO per command. Cancelling a future must release its reservation, including
/// when it is still waiting behind another request or the transport fails.
pub struct MultiQueue<K, V> {
    queues: Mutex<HashMap<K, VecDeque<Entry<V>>>>,
}

impl<K: Hash + Eq + Copy, V> MultiQueue<K, V> {
    pub fn new() -> Self {
        Self {
            queues: Mutex::default(),
        }
    }

    pub fn add(&self, key: K) -> MultiQueueHandle<'_, K, V> {
        let mut queues = self.queues.lock().unwrap();
        self.reserve(key, queues.entry(key).or_default())
    }

    /// Reserve a contiguous batch so another writer cannot split a multi-packet reply.
    pub fn add_n(&self, key: K, num: usize) -> VecDeque<MultiQueueHandle<'_, K, V>> {
        let mut queues = self.queues.lock().unwrap();
        let queue = queues.entry(key).or_default();
        std::iter::repeat_with(|| self.reserve(key, queue))
            .take(num)
            .collect()
    }

    fn reserve(&self, key: K, queue: &mut VecDeque<Entry<V>>) -> MultiQueueHandle<'_, K, V> {
        let ready = Arc::new(Notify::new());
        if queue.is_empty() {
            ready.notify_one();
        }
        let (reply, receiver) = oneshot::channel();
        queue.push_back(Entry {
            ready: ready.clone(),
            reply,
        });
        MultiQueueHandle {
            owner: self,
            key,
            ready,
            receiver,
        }
    }

    /// Return unsolicited packets to the caller without cloning their payload.
    pub fn pop(&self, key: &K, value: V) -> Result<(), V> {
        let mut queues = self.queues.lock().unwrap();
        let Some(queue) = queues.get_mut(key) else {
            return Err(value);
        };
        let Some(entry) = queue.pop_front() else {
            return Err(value);
        };
        if let Some(next) = queue.front() {
            next.ready.notify_one();
        }
        entry.reply.send(value)
    }
}

pub struct MultiQueueHandle<'a, K: Hash + Eq, V> {
    owner: &'a MultiQueue<K, V>,
    key: K,
    ready: Arc<Notify>,
    receiver: oneshot::Receiver<V>,
}

impl<K: Hash + Eq, V> MultiQueueHandle<'_, K, V> {
    pub async fn wait_for_start(&self) {
        self.ready.notified().await;
    }

    pub async fn wait_for_value(mut self) -> V {
        self.receive().await
    }

    pub async fn receive(&mut self) -> V {
        (&mut self.receiver)
            .await
            .expect("the live reservation owns its sender")
    }
}

impl<K: Hash + Eq, V> Drop for MultiQueueHandle<'_, K, V> {
    fn drop(&mut self) {
        let mut queues = self.owner.queues.lock().unwrap();
        let Some(queue) = queues.get_mut(&self.key) else {
            return;
        };
        if let Some(index) = queue
            .iter()
            .position(|e| Arc::ptr_eq(&e.ready, &self.ready))
        {
            queue.remove(index);
            if index == 0
                && let Some(next) = queue.front()
            {
                next.ready.notify_one();
            }
        }
        if queue.is_empty() {
            queues.remove(&self.key);
        }
    }
}

#[cfg(test)]
mod tests {
    use std::{ops::RangeInclusive, time::Duration};

    use super::*;

    #[tokio::test(start_paused = true)]
    async fn test_independent_queues() {
        const RANGE: RangeInclusive<i8> = 1..=5;
        let queues: MultiQueue<i8, i8> = MultiQueue::new();
        let mut queue1_handles = RANGE.map(|_| queues.add(1)).collect::<VecDeque<_>>();
        let mut queue2_handles = RANGE.map(|_| queues.add(2)).collect::<VecDeque<_>>();

        for i in RANGE {
            queues.pop(&1, i).unwrap();
            queues.pop(&2, -i).unwrap();
        }
        for i in RANGE {
            let handle = queue1_handles.pop_front().unwrap();
            assert_eq!(
                tokio::time::timeout(Duration::from_millis(1), handle.wait_for_value()).await,
                Ok(i)
            );
        }
        for i in RANGE {
            let handle = queue2_handles.pop_front().unwrap();
            assert_eq!(
                tokio::time::timeout(Duration::from_millis(1), handle.wait_for_value()).await,
                Ok(-i)
            );
        }
    }

    #[tokio::test(start_paused = true)]
    async fn test_cancel() {
        let queues = MultiQueue::<i8, i8>::new();
        let first = queues.add(0);
        let second = queues.add(0);
        let third = queues.add(0);
        drop(second);
        queues.pop(&0, 1).unwrap();
        queues.pop(&0, 3).unwrap();
        assert_eq!(
            tokio::time::timeout(Duration::from_millis(1), first.wait_for_value()).await,
            Ok(1)
        );
        assert_eq!(
            tokio::time::timeout(Duration::from_millis(1), third.wait_for_value()).await,
            Ok(3)
        );
    }

    #[tokio::test(start_paused = true)]
    async fn cancellation_preserves_fifo_and_wakes_successor() {
        let queues = MultiQueue::<u8, u8>::new();
        let first = queues.add(1);
        let middle = queues.add(1);
        let last = queues.add(1);
        drop(middle);
        assert!(
            tokio::time::timeout(Duration::from_millis(1), last.wait_for_start())
                .await
                .is_err()
        );
        drop(first);
        tokio::time::timeout(Duration::from_millis(1), last.wait_for_start())
            .await
            .unwrap();
        queues.pop(&1, 42).unwrap();
        assert_eq!(last.wait_for_value().await, 42);
        assert!(queues.queues.lock().unwrap().is_empty());
    }
}

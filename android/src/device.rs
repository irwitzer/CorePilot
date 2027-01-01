use std::sync::{Arc, Mutex};

use openscq30_lib::device::OpenSCQ30Device as LibOpenSCQ30Device;
use tokio::task::JoinHandle;

use crate::serializable;

// Keep playback level out of all Android surfaces, including widgets and restored presets.
// EQ band gains (VolumeAdjustments) and hardware key assignments are independent settings.
pub(crate) fn app_setting(id: &openscq30_lib::settings::SettingId) -> bool {
    use openscq30_lib::settings::SettingId::*;
    !matches!(
        id,
        Volume
            | VolumeBalance
            | LimitHighVolume
            | LimitHighVolumeDbLimit
            | LimitHighVolumeRefreshRate
            | Alarm1Volume
            | Alarm2Volume
            | Alarm3Volume
            | Alarm4Volume
            | Alarm5Volume
    )
}

#[derive(uniffi::Object)]
pub struct OpenSCQ30Device {
    pub(crate) address: macaddr::MacAddr6,
    pub inner: Arc<dyn LibOpenSCQ30Device + Send + Sync>,
    connection_status_callback: Arc<Mutex<Option<Arc<dyn ConnectionStatusCallback>>>>,
    connection_status_handle: JoinHandle<()>,
    watch_for_changes_callback: Arc<Mutex<Option<Arc<dyn NotificationCallback>>>>,
    watch_for_changes_handle: JoinHandle<()>,
}

impl Drop for OpenSCQ30Device {
    fn drop(&mut self) {
        self.connection_status_handle.abort();
        self.watch_for_changes_handle.abort();
    }
}

impl OpenSCQ30Device {
    pub async fn new(
        inner: Arc<dyn LibOpenSCQ30Device + Send + Sync>,
        address: macaddr::MacAddr6,
    ) -> Self {
        let connection_status_callback: Arc<Mutex<Option<Arc<dyn ConnectionStatusCallback>>>> =
            Default::default();
        let connection_status_handle = {
            let connection_status_callback = connection_status_callback.clone();
            let inner = inner.clone();
            tokio::spawn(async move {
                let mut status = inner.connection_status();
                loop {
                    if status.changed().await.is_err() {
                        break;
                    }
                    let callback = connection_status_callback.lock().unwrap().clone();
                    if let Some(callback) = callback {
                        let current = status.borrow_and_update().to_owned();
                        callback.on_change(serializable::ConnectionStatus(current));
                    }
                }
            })
        };
        let watch_for_changes_callback: Arc<Mutex<Option<Arc<dyn NotificationCallback>>>> =
            Default::default();
        let watch_for_changes_handle = {
            let watch_for_changes_callback = watch_for_changes_callback.clone();
            let inner = inner.clone();
            tokio::spawn(async move {
                let mut watcher = inner.watch_for_changes();
                loop {
                    if watcher.changed().await.is_err() {
                        break;
                    }
                    let callback = watch_for_changes_callback.lock().unwrap().clone();
                    if let Some(callback) = callback {
                        callback.on_notify();
                    }
                }
            })
        };
        Self {
            inner,
            address,
            connection_status_callback,
            connection_status_handle,
            watch_for_changes_callback,
            watch_for_changes_handle,
        }
    }
}

#[uniffi::export(async_runtime = "tokio")]
impl OpenSCQ30Device {
    pub fn set_connection_status_callback(&self, callback: Arc<dyn ConnectionStatusCallback>) {
        *self.connection_status_callback.lock().unwrap() = Some(callback);
    }

    fn set_watch_for_changes_callback(&self, callback: Arc<dyn NotificationCallback>) {
        *self.watch_for_changes_callback.lock().unwrap() = Some(callback);
    }

    pub async fn inspect_status(&self) -> Result<bool, crate::OpenSCQ30Error> {
        self.inner.inspect_status().await.map_err(Into::into)
    }

    pub fn model(&self) -> serializable::DeviceModel {
        serializable::DeviceModel(self.inner.model())
    }

    pub fn categories(&self) -> Vec<serializable::CategoryId> {
        self.inner
            .categories()
            .into_iter()
            .filter(|id| *id != openscq30_lib::settings::CategoryId::LimitHighVolume)
            .map(serializable::CategoryId)
            .collect()
    }

    pub fn settings_in_category(
        &self,
        category_id: serializable::CategoryId,
    ) -> Vec<serializable::SettingId> {
        self.inner
            .settings_in_category(&category_id.0)
            .into_iter()
            .filter(app_setting)
            .map(serializable::SettingId)
            .collect()
    }

    /// One FFI transition per displayed category, including optional settings.
    /// Passing None reads all categories in display order for the preset editor.
    pub fn read_settings(&self, category: Option<serializable::CategoryId>) -> Vec<SettingEntry> {
        let categories = match category {
            Some(id) => vec![id.0],
            None => self.inner.categories(),
        };
        categories
            .into_iter()
            .flat_map(|id| self.inner.settings_in_category(&id))
            .filter(app_setting)
            .filter_map(|id| {
                self.inner.setting(&id).map(|value| SettingEntry {
                    id: serializable::SettingId(id),
                    value: serializable::Setting(value),
                })
            })
            .collect()
    }

    pub fn setting(&self, setting_id: serializable::SettingId) -> Option<serializable::Setting> {
        if !app_setting(&setting_id.0) {
            return None;
        }
        self.inner.setting(&setting_id.0).map(serializable::Setting)
    }

    pub async fn locate_earbud(&self, right: bool, search: Arc<EarbudSearch>) -> Option<bool> {
        self.inner
            .locate_earbud(right, search.stop.subscribe(), search.active.clone())
            .await
    }

    pub async fn set_setting_values(
        &self,
        setting_values: Vec<SettingIdValuePair>,
    ) -> Result<(), crate::OpenSCQ30Error> {
        self.inner
            .set_setting_values(
                setting_values
                    .into_iter()
                    .filter(|pair| app_setting(&pair.setting.0))
                    .map(|pair| (pair.setting.0, pair.value.0))
                    .collect(),
            )
            .await
            .map_err(Into::into)
    }
}

#[derive(uniffi::Record)]
pub struct SettingIdValuePair {
    setting: serializable::SettingId,
    value: serializable::Value,
}

#[uniffi::export(with_foreign)]
pub trait ConnectionStatusCallback: Send + Sync {
    fn on_change(&self, connection_status: serializable::ConnectionStatus);
}

#[uniffi::export(with_foreign)]
pub trait NotificationCallback: Send + Sync {
    fn on_notify(&self);
}

#[derive(uniffi::Record)]
pub struct SettingEntry {
    id: serializable::SettingId,
    value: serializable::Setting,
}

/// One handle per tap. Stop is latched even if Android calls it before the async start is polled.
#[derive(uniffi::Object)]
pub struct EarbudSearch {
    stop: tokio::sync::watch::Sender<bool>,
    active: tokio::sync::watch::Sender<bool>,
}

#[uniffi::export(async_runtime = "tokio")]
impl EarbudSearch {
    #[uniffi::constructor]
    pub fn new() -> Self {
        Self {
            stop: tokio::sync::watch::channel(false).0,
            active: tokio::sync::watch::channel(false).0,
        }
    }

    pub fn stop(&self) {
        self.stop.send_replace(true);
    }

    pub async fn await_activation(&self) {
        let _ = self.active.subscribe().wait_for(|active| *active).await;
    }
}

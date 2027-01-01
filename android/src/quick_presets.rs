use crate::{device::OpenSCQ30Device, serializable};

#[derive(uniffi::Object)]
pub struct QuickPresetsHandler {
    pub inner: openscq30_lib::quick_presets::QuickPresetsHandler,
}

#[uniffi::export(async_runtime = "tokio")]
impl QuickPresetsHandler {
    pub async fn quick_presets(
        &self,
        device: &OpenSCQ30Device,
    ) -> Result<Vec<serializable::QuickPreset>, crate::OpenSCQ30Error> {
        let mut quick_presets = self
            .inner
            .for_device(device.address)
            .quick_presets(device.inner.as_ref())
            .await?;
        for preset in &mut quick_presets {
            preset
                .fields
                .retain(|field| preset_setting(&field.setting_id));
        }
        Ok(quick_presets
            .into_iter()
            .map(serializable::QuickPreset)
            .collect())
    }

    /// Saving an explicit draft never calls a driver setter. Validate the feature set
    /// again because the connected firmware or its capabilities may have changed.
    pub async fn save_selection(
        &self,
        device: &OpenSCQ30Device,
        preset: serializable::QuickPreset,
    ) -> Result<bool, crate::OpenSCQ30Error> {
        let preset = preset.0;
        let mut ids = std::collections::HashSet::new();
        if preset.name.trim().is_empty()
            || preset.name.len() > 512
            || preset.fields.is_empty()
            || !preset.fields.iter().all(|field| {
                field.is_enabled
                    && ids.insert(field.setting_id)
                    && preset_setting(&field.setting_id)
                    && device
                        .inner
                        .setting(&field.setting_id)
                        .is_some_and(|setting| setting.mode().is_writable())
            })
        {
            return Ok(false);
        }
        self.inner
            .for_device(device.address)
            .save_selection(device.inner.as_ref(), preset)
            .await?;
        Ok(true)
    }

    pub async fn activate(
        &self,
        device: &OpenSCQ30Device,
        name: &str,
    ) -> Result<(), crate::OpenSCQ30Error> {
        self.inner
            .for_device(device.address)
            .activate_filtered(device.inner.as_ref(), name, preset_setting)
            .await
            .map_err(Into::into)
    }

    pub async fn delete(
        &self,
        device: &OpenSCQ30Device,
        name: String,
    ) -> Result<(), crate::OpenSCQ30Error> {
        self.inner
            .for_device(device.address)
            .delete(device.inner.as_ref(), name)
            .await
            .map_err(Into::into)
    }
}

fn preset_setting(id: &openscq30_lib::settings::SettingId) -> bool {
    use openscq30_lib::settings::SettingId::*;
    crate::device::app_setting(id)
        && !matches!(
            id,
            PowerOff
                | BoomPlayback
                | BoomRefresh
                | DualConnections
                | DualConnectionsDevices
                | ImportCustomEqualizerProfiles
                | ExportCustomEqualizerProfiles
        )
}

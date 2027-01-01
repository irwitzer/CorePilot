use super::{
    Connection, DeviceModel, PairedDevice, QuickPreset, Result, equalizer_profile, paired_device,
    type_conversions::SqliteDeviceModel,
};
use serde::{Deserialize, Serialize};

#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Snapshot {
    devices: Vec<PairedDevice>,
    #[serde(default)]
    presets: Vec<(DeviceModel, QuickPreset)>,
    #[serde(default)]
    device_presets: Vec<(String, DeviceModel, QuickPreset)>,
    #[serde(default)]
    device_equalizers: Vec<(String, DeviceModel, String, Vec<i16>)>,
    equalizers: Vec<(DeviceModel, String, Vec<i16>)>,
}

pub(super) fn export(db: &mut Connection) -> Result<String> {
    let tx = db.transaction()?;
    let devices = paired_device::fetch_all(&tx)?
        .into_iter()
        .filter(|d| !d.is_demo)
        .collect::<Vec<_>>();
    let mut presets = Vec::new();
    let mut equalizers = Vec::new();
    let mut device_presets = Vec::new();
    let mut device_equalizers = Vec::new();
    for row in tx
        .prepare("SELECT device_model,name,json(fields),owner FROM quick_preset ORDER BY 1,2,4")?
        .query_map([], |r| {
            Ok((
                r.get::<_, SqliteDeviceModel>(0)?.0,
                r.get::<_, String>(1)?,
                r.get::<_, String>(2)?,
                r.get::<_, String>(3)?,
            ))
        })?
    {
        let (model, name, json, owner) = row?;
        let preset = QuickPreset {
            name,
            fields: serde_json::from_str(&json)?,
        };
        if owner.is_empty() {
            presets.push((model, preset));
        } else if matches_owner(&devices, &owner, model) {
            device_presets.push((owner, model, preset));
        }
    }
    for row in tx
        .prepare("SELECT device_model,name,volume_adjustments,owner FROM equalizer_profile ORDER BY 1,2,4")?
        .query_map([], |r| {
            Ok((
                r.get::<_, SqliteDeviceModel>(0)?.0,
                r.get::<_, String>(1)?,
                r.get::<_, String>(2)?,
                r.get::<_, String>(3)?,
            ))
        })?
    {
        let (model, name, json, owner) = row?;
        let bands = serde_json::from_str(&json)?;
        if owner.is_empty() {
            equalizers.push((model, name, bands));
        } else if matches_owner(&devices, &owner, model) {
            device_equalizers.push((owner, model, name, bands));
        }
    }
    Ok(serde_json::to_string(&Snapshot {
        devices,
        device_presets,
        device_equalizers,
        presets,
        equalizers,
    })?)
}

fn matches_owner(devices: &[PairedDevice], owner: &str, model: DeviceModel) -> bool {
    devices
        .iter()
        .any(|d| d.model == model && d.mac_address.to_string() == owner && !d.is_demo)
}

/// Android used to share profiles between all products of one model. Copy each
/// original to all existing owners atomically before dropping the shared entry.
pub(super) fn scope_legacy(db: &mut Connection) -> Result<()> {
    let tx = db.transaction()?;
    copy_legacy(&tx)?;
    tx.commit()?;
    Ok(())
}

fn copy_legacy(tx: &Connection) -> Result<()> {
    tx.execute_batch(
        "INSERT INTO quick_preset(owner,device_model,name,fields,created_at)
         SELECT d.mac_address,q.device_model,q.name,q.fields,q.created_at
         FROM quick_preset q JOIN paired_device d ON q.device_model=d.model
         WHERE q.owner='' AND d.is_demo=0;
         DELETE FROM quick_preset WHERE owner='' AND device_model IN (SELECT model FROM paired_device WHERE is_demo=0);
         INSERT INTO equalizer_profile(owner,device_model,name,volume_adjustments,created_at)
         SELECT d.mac_address,e.device_model,e.name,e.volume_adjustments,e.created_at
         FROM equalizer_profile e JOIN paired_device d ON e.device_model=d.model
         WHERE e.owner='' AND d.is_demo=0;
         DELETE FROM equalizer_profile WHERE owner='' AND device_model IN (SELECT model FROM paired_device WHERE is_demo=0);"
    )?;
    Ok(())
}

pub(super) fn restore(db: &mut Connection, data: String, apply: bool) -> Result<()> {
    restore_impl(db, data, apply, false)
}

pub(super) fn restore_impl(
    db: &mut Connection,
    data: String,
    apply: bool,
    individual: bool,
) -> Result<()> {
    let snapshot: Snapshot = serde_json::from_str(&data)?;
    let tx = db.transaction()?;
    tx.execute("DELETE FROM paired_device WHERE is_demo=0", [])?;
    tx.execute("DELETE FROM quick_preset", [])?;
    tx.execute("DELETE FROM equalizer_profile", [])?;
    for &d in &snapshot.devices {
        if d.is_demo {
            return Err(rusqlite::Error::InvalidQuery.into());
        }
        paired_device::insert(&tx, d)?;
    }
    for (owner, model, preset) in snapshot.device_presets.into_iter().chain(
        snapshot
            .presets
            .into_iter()
            .map(|(model, preset)| (String::new(), model, preset)),
    ) {
        if !owner.is_empty() && !matches_owner(&snapshot.devices, &owner, model) {
            return Err(rusqlite::Error::InvalidQuery.into());
        }
        tx.execute(
            "INSERT INTO quick_preset(device_model,name,fields,owner) VALUES (?1,?2,jsonb(?3),?4)",
            (
                SqliteDeviceModel(model),
                preset.name,
                serde_json::to_string(&preset.fields)?,
                owner,
            ),
        )?;
    }
    for (model, name, bands) in snapshot.equalizers {
        equalizer_profile::upsert(&tx, "", model, name, bands)?;
    }
    for (owner, model, name, bands) in snapshot.device_equalizers {
        if !matches_owner(&snapshot.devices, &owner, model) {
            return Err(rusqlite::Error::InvalidQuery.into());
        }
        equalizer_profile::upsert(&tx, &owner, model, name, bands)?;
    }
    if individual {
        copy_legacy(&tx)?;
    }
    if apply {
        tx.commit()?;
    } else {
        tx.rollback()?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[tokio::test]
    async fn restore_is_validated_and_transactional() {
        let db = super::super::OpenSCQ30Database::new_in_memory()
            .await
            .unwrap();
        let empty = db.export_settings().await.unwrap();
        let m = DeviceModel::SoundcoreA3968;
        db.insert_paired_device(PairedDevice {
            model: m,
            mac_address: "11:22:33:44:55:66".parse().unwrap(),
            is_demo: false,
        })
        .await
        .unwrap();
        db.upsert_equalizer_profile(m, "Rock".into(), vec![1, 2, 3])
            .await
            .unwrap();
        db.upsert_quick_preset(
            m,
            QuickPreset {
                name: "Quiet".into(),
                fields: vec![],
            },
        )
        .await
        .unwrap();
        let full = db.export_settings().await.unwrap();
        db.restore_settings(empty.clone(), false).await.unwrap();
        assert_eq!(db.export_settings().await.unwrap(), full);
        assert!(db.restore_settings("broken".into(), true).await.is_err());
        db.restore_settings(empty.clone(), true).await.unwrap();
        assert_eq!(db.export_settings().await.unwrap(), empty);
        db.restore_settings(full.clone(), true).await.unwrap();
        assert_eq!(db.export_settings().await.unwrap(), full);
    }

    #[tokio::test]
    async fn identical_models_keep_independent_profiles_across_upgrade_restore_and_removal() {
        let db = super::super::OpenSCQ30Database::new_in_memory()
            .await
            .unwrap();
        let model = DeviceModel::SoundcoreA3968;
        let left = "01:02:03:04:05:06".parse().unwrap();
        let right = "01:02:03:04:05:07".parse().unwrap();
        for mac_address in [left, right] {
            db.insert_paired_device(PairedDevice {
                model,
                mac_address,
                is_demo: false,
            })
            .await
            .unwrap();
        }
        db.upsert_quick_preset(
            model,
            QuickPreset {
                name: "Day".into(),
                fields: vec![],
            },
        )
        .await
        .unwrap();
        db.upsert_equalizer_profile(model, "Same".into(), vec![1])
            .await
            .unwrap();
        let legacy = db.export_settings().await.unwrap();
        db.scope_legacy_profiles().await.unwrap();
        db.scope_legacy_profiles().await.unwrap();
        let first = db.for_device(left);
        let second = db.for_device(right);
        first
            .delete_quick_preset(model, "Day".into())
            .await
            .unwrap();
        first
            .upsert_equalizer_profile(model, "Same".into(), vec![2])
            .await
            .unwrap();
        let different = db.export_settings().await.unwrap();
        db.restore_profiles(legacy, true, true).await.unwrap();
        assert_eq!(first.fetch_all_quick_presets(model).await.unwrap().len(), 1);
        db.restore_profiles(different, true, true).await.unwrap();
        assert!(
            first
                .fetch_all_quick_presets(model)
                .await
                .unwrap()
                .is_empty()
        );
        assert_eq!(
            second.fetch_all_quick_presets(model).await.unwrap().len(),
            1
        );
        assert_eq!(
            first
                .fetch_equalizer_profile(model, "Same".into())
                .await
                .unwrap(),
            vec![2]
        );
        assert_eq!(
            second
                .fetch_equalizer_profile(model, "Same".into())
                .await
                .unwrap(),
            vec![1]
        );
        db.delete_paired_device(right).await.unwrap();
        assert!(
            second
                .fetch_all_equalizer_profiles(model)
                .await
                .unwrap()
                .is_empty()
        );
        assert!(
            second
                .fetch_all_quick_presets(model)
                .await
                .unwrap()
                .is_empty()
        );
        assert_eq!(
            first
                .fetch_all_equalizer_profiles(model)
                .await
                .unwrap()
                .len(),
            1
        );
    }
}

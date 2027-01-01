use super::{
    Connection, DeviceModel, PairedDevice, QuickPreset, Result, equalizer_profile, paired_device,
    type_conversions::SqliteDeviceModel,
};
use serde::{Deserialize, Serialize};

#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Snapshot {
    devices: Vec<PairedDevice>,
    presets: Vec<(DeviceModel, QuickPreset)>,
    equalizers: Vec<(DeviceModel, String, Vec<i16>)>,
}

pub(super) fn export(db: &mut Connection) -> Result<String> {
    let tx = db.transaction()?;
    let devices = paired_device::fetch_all(&tx)?
        .into_iter()
        .filter(|d| !d.is_demo)
        .collect();
    let mut presets = Vec::new();
    let mut equalizers = Vec::new();
    for row in tx
        .prepare("SELECT device_model,name,json(fields) FROM quick_preset ORDER BY 1,2")?
        .query_map([], |r| {
            Ok((
                r.get::<_, SqliteDeviceModel>(0)?.0,
                r.get::<_, String>(1)?,
                r.get::<_, String>(2)?,
            ))
        })?
    {
        let (model, name, json) = row?;
        presets.push((
            model,
            QuickPreset {
                name,
                fields: serde_json::from_str(&json)?,
            },
        ));
    }
    for row in tx
        .prepare("SELECT device_model,name,volume_adjustments FROM equalizer_profile ORDER BY 1,2")?
        .query_map([], |r| {
            Ok((
                r.get::<_, SqliteDeviceModel>(0)?.0,
                r.get::<_, String>(1)?,
                r.get::<_, String>(2)?,
            ))
        })?
    {
        let (model, name, json) = row?;
        equalizers.push((model, name, serde_json::from_str(&json)?));
    }
    Ok(serde_json::to_string(&Snapshot {
        devices,
        presets,
        equalizers,
    })?)
}

pub(super) fn restore(db: &mut Connection, data: String, apply: bool) -> Result<()> {
    let snapshot: Snapshot = serde_json::from_str(&data)?;
    let tx = db.transaction()?;
    tx.execute("DELETE FROM paired_device WHERE is_demo=0", [])?;
    tx.execute("DELETE FROM quick_preset", [])?;
    tx.execute("DELETE FROM equalizer_profile", [])?;
    for d in snapshot.devices {
        if d.is_demo {
            return Err(rusqlite::Error::InvalidQuery.into());
        }
        paired_device::insert(&tx, d)?;
    }
    for (model, preset) in snapshot.presets {
        tx.execute(
            "INSERT INTO quick_preset(device_model,name,fields) VALUES (?1,?2,jsonb(?3))",
            (
                SqliteDeviceModel(model),
                preset.name,
                serde_json::to_string(&preset.fields)?,
            ),
        )?;
    }
    for (model, name, bands) in snapshot.equalizers {
        equalizer_profile::upsert(&tx, model, name, bands)?;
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
}

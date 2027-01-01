//! Read-only UniFFI contract. No raw Bluetooth frame or device address crosses this boundary.
use openscq30_lib::inspection::{self, Evidence, Profile, SourceReport};

#[derive(uniffi::Record)]
pub struct InspectionSnapshot {
    pub label: String,
    pub model: String,
    pub firmware: String,
    pub cached_profile: String,
    pub confirmed_model: String,
    pub driver_model: String,
    pub services: Vec<String>,
    pub linked: bool,
    pub permitted: bool,
    pub busy: bool,
}

#[derive(uniffi::Record)]
pub struct InspectionPlan {
    pub revision: u32,
    pub profile: String,
    pub reason: String,
    pub endpoint: bool,
}

#[uniffi::export]
pub fn inspect_profile(snapshot: InspectionSnapshot) -> InspectionPlan {
    let result = inspection::plan(&Evidence {
        linked: snapshot.linked,
        permitted: snapshot.permitted,
        label: &snapshot.label,
        model: &snapshot.model,
        firmware: &snapshot.firmware,
        cached: Profile::from_code(&snapshot.cached_profile),
        confirmed: Profile::from_code(&snapshot.confirmed_model),
        services: &snapshot.services,
        driver: Profile::from_code(&snapshot.driver_model),
        busy: snapshot.busy,
    });
    InspectionPlan {
        revision: inspection::REVISION,
        profile: result.profile.map(Profile::id).unwrap_or_default().into(),
        reason: format!("{:?}", result.decision),
        endpoint: result.endpoint,
    }
}

#[derive(uniffi::Record)]
pub struct SourceFinding {
    pub reason: String,
    pub saved: u32,
    pub active: u32,
}

#[uniffi::export]
pub fn inspect_sources(
    dual: Option<bool>,
    saved: Vec<String>,
    active: Vec<String>,
    complete: bool,
) -> SourceFinding {
    let (reason, saved, active) = match inspection::source_report(dual, &saved, &active, complete) {
        SourceReport::Counts { saved, active } => ("Counts", saved, active),
        SourceReport::Disabled => ("Disabled", 0, 0),
        SourceReport::ObservedOnly => ("Observed", 0, 0),
        SourceReport::Incomplete => ("Incomplete", 0, 0),
    };
    SourceFinding {
        reason: reason.into(),
        saved: saved as u32,
        active: active as u32,
    }
}

#[uniffi::export]
pub fn compare_playback(samples: Vec<bool>) -> bool {
    let masked = samples
        .into_iter()
        .map(|value| vec![i32::from(value)])
        .collect::<Vec<_>>();
    inspection::compare(&masked, true) == [0]
}

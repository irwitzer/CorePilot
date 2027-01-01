//! Pure, versioned inspection policy. This module has no I/O, connection or write API.
//! Service names are hints; only a fresh SDP record identifies a classic endpoint.

pub const REVISION: u32 = 1;
pub const STANDARD_MS: u32 = 70_000;
pub const MODEL_MS: u32 = 20_000;
pub const MODEL_REQUESTS: u8 = 6;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Profile {
    MotionBoom,
    SelectGo,
    Sport,
}

impl Profile {
    pub fn id(self) -> &'static str {
        match self {
            Self::MotionBoom => "A3118",
            Self::SelectGo => "A31B1",
            Self::Sport => "A3968",
        }
    }

    pub fn from_code(raw: &str) -> Option<Self> {
        match raw.trim().to_ascii_uppercase().as_str() {
            "SOUNDCOREA3118" | "A3118" => Some(Self::MotionBoom),
            "SOUNDCOREA31B1" | "A31B1" => Some(Self::SelectGo),
            "SOUNDCOREA3968" | "A3968" => Some(Self::Sport),
            _ => None,
        }
    }

    fn from_label(raw: &str) -> Option<Self> {
        let compact = raw
            .split_whitespace()
            .collect::<String>()
            .to_ascii_lowercase();
        match compact.strip_prefix("soundcore").unwrap_or(&compact) {
            "motionboom" => Some(Self::MotionBoom),
            "select4go" => Some(Self::SelectGo),
            "sportx20" => Some(Self::Sport),
            _ => Self::from_code(raw),
        }
    }

    pub(crate) fn required_firmware(self) -> Option<&'static str> {
        match self {
            Self::MotionBoom => Some("00.55"),
            Self::SelectGo => Some("4.3.6"),
            Self::Sport => None,
        }
    }
}

const BOOM: &str = "0cf12d31-fac3-4553-bd80-d6832e7b3118";
const SELECT: &str = "0cf12d31-fac3-4553-bd80-d6832e7b31b1";

#[derive(Default)]
pub struct Evidence<'a> {
    pub linked: bool,
    pub permitted: bool,
    pub label: &'a str,
    pub model: &'a str,
    pub firmware: &'a str,
    pub cached: Option<Profile>,
    pub confirmed: Option<Profile>,
    pub services: &'a [String],
    pub driver: Option<Profile>,
    pub busy: bool,
}

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Decision {
    Offline,
    Permission,
    Basic,
    ServiceMissing,
    Conflict,
    ConfirmModel,
    FirmwareMissing,
    Variant,
    Busy,
    Driver,
    MotionBoomStatus,
    SelectGoStatus,
    SourceStatus,
}

#[derive(Debug, PartialEq, Eq)]
pub struct Plan {
    pub profile: Option<Profile>,
    pub decision: Decision,
    pub endpoint: bool,
}

pub fn plan(e: &Evidence<'_>) -> Plan {
    use Decision::*;
    let has = |id| {
        e.services
            .iter()
            .any(|entry| entry.eq_ignore_ascii_case(id))
    };
    let service = match (has(BOOM), has(SELECT)) {
        (true, false) => Some(Profile::MotionBoom),
        (false, true) => Some(Profile::SelectGo),
        _ => None,
    };
    let code = Profile::from_code(e.model);
    let hint = Profile::from_label(e.label);
    let profile = e
        .driver
        .or(service)
        .or(code)
        .or(e.confirmed)
        .or(e.cached)
        .or(hint);
    let endpoint = service.is_some();
    let conflict = (has(BOOM) && has(SELECT))
        || [service, code, e.driver, e.confirmed, e.cached]
            .into_iter()
            .flatten()
            .any(|p| Some(p) != profile)
        || (!e.model.trim().is_empty() && code.is_none() && profile.is_some());
    let decision = if !e.permitted {
        Permission
    } else if !e.linked {
        Offline
    } else if conflict {
        Conflict
    } else if e.busy {
        Busy
    } else if let Some(selected) = profile {
        if e.driver.is_some() {
            // A live driver has already validated its own status. Never acquire a second transport.
            if selected == Profile::Sport {
                SourceStatus
            } else {
                Driver
            }
        } else if !endpoint {
            ServiceMissing
        } else if code.is_none() && e.confirmed.is_none() {
            ConfirmModel
        } else if e.firmware.is_empty() {
            FirmwareMissing
        } else if selected.required_firmware() != Some(e.firmware) {
            Variant
        } else {
            match selected {
                Profile::MotionBoom => MotionBoomStatus,
                Profile::SelectGo => SelectGoStatus,
                Profile::Sport => ServiceMissing,
            }
        }
    } else {
        Basic
    };
    Plan {
        profile,
        decision,
        endpoint,
    }
}

/// A session is local to one selected device and one monotonically increasing run.
/// No Bluetooth identifier or transport byte is needed to compare observations.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Run {
    pub target: u64,
    pub generation: u64,
}

#[derive(Debug)]
pub struct Budget {
    run: Run,
    requests: u8,
    closed: bool,
}

impl Budget {
    pub fn new(run: Run) -> Self {
        Self {
            run,
            requests: 0,
            closed: false,
        }
    }

    pub fn close(&mut self) {
        self.closed = true;
    }

    pub fn current(&self, run: Run, elapsed_ms: u32) -> bool {
        !self.closed && self.run == run && elapsed_ms < STANDARD_MS
    }

    pub fn reserve(&mut self, run: Run, elapsed_ms: u32, model_ms: u32) -> bool {
        if !self.current(run, elapsed_ms) || model_ms >= MODEL_MS || self.requests >= MODEL_REQUESTS
        {
            self.close();
            return false;
        }
        self.requests += 1;
        true
    }
}

#[derive(Debug, PartialEq, Eq)]
pub enum SourceReport {
    Disabled,
    ObservedOnly,
    Incomplete,
    Counts { saved: usize, active: usize },
}

pub fn source_report(
    dual: Option<bool>,
    saved: &[String],
    active: &[String],
    complete: bool,
) -> SourceReport {
    match dual {
        None => SourceReport::ObservedOnly,
        Some(false) => SourceReport::Disabled,
        Some(true) => {
            let distinct = |data: &[String]| {
                data.iter().collect::<std::collections::HashSet<_>>().len() == data.len()
            };
            if !complete
                || saved.is_empty()
                || !distinct(saved)
                || !distinct(active)
                || active.len() > 2
                || saved.iter().any(|id| id.is_empty())
                || !active.iter().all(|id| saved.contains(id))
            {
                return SourceReport::Incomplete;
            }
            SourceReport::Counts {
                saved: saved.len(),
                active: active.len(),
            }
        }
    }
}

/// Compare only approved, non-identifying fields. Require quiet controls and two A-B-A cycles.
/// A candidate is observational; it never becomes a writable setting.
pub fn compare(samples: &[Vec<i32>], same_route: bool) -> Vec<usize> {
    if !same_route || samples.len() != 7 || samples.iter().any(|s| s.len() != samples[0].len()) {
        return Vec::new();
    }
    (0..samples[0].len())
        .filter(|&i| {
            let a = samples[0][i];
            let b = samples[2][i];
            a != b && [1, 3, 4, 6].iter().all(|&j| samples[j][i] == a) && samples[5][i] == b
        })
        .collect()
}

#[cfg(test)]
mod jbl;
#[cfg(test)]
mod tests;

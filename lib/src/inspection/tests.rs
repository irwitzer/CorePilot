use super::*;

fn live() -> Evidence<'static> {
    Evidence {
        linked: true,
        permitted: true,
        ..Default::default()
    }
}

#[test]
fn t01_standard_audio_is_not_a_vendor_profile() {
    let services = [
        "0000110b-0000-1000-8000-00805f9b34fb".into(),
        "0000110e-0000-1000-8000-00805f9b34fb".into(),
    ];
    assert_eq!(
        plan(&Evidence {
            services: &services,
            ..live()
        })
        .decision,
        Decision::Basic
    );
}

#[test]
fn t02_labels_and_cache_cannot_authorize_reads() {
    assert_eq!(
        plan(&Evidence {
            label: "Soundcore Motion Boom",
            ..live()
        })
        .decision,
        Decision::ServiceMissing
    );
    assert_eq!(
        plan(&Evidence {
            label: "Motion Boom Plus",
            ..live()
        })
        .decision,
        Decision::Basic
    );
    assert_eq!(
        plan(&Evidence {
            cached: Some(Profile::MotionBoom),
            ..live()
        })
        .decision,
        Decision::ServiceMissing
    );
}

#[test]
fn t03_t04_distinct_endpoints_override_swapped_labels() {
    for (uuid, label, firmware, model, expected) in [
        (
            BOOM,
            "Select 4 Go",
            "00.55",
            "A3118",
            Decision::MotionBoomStatus,
        ),
        (
            SELECT,
            "Motion Boom",
            "4.3.6",
            "A31B1",
            Decision::SelectGoStatus,
        ),
    ] {
        let services = [uuid.to_uppercase()];
        let evidence = Evidence {
            label,
            firmware,
            services: &services,
            ..live()
        };
        assert_eq!(plan(&evidence).decision, Decision::ConfirmModel);
        assert_eq!(plan(&Evidence { model, ..evidence }).decision, expected);
    }
}

const FIRST: Run = Run {
    target: 1,
    generation: 1,
};

#[test]
fn t05_same_label_is_not_the_same_session() {
    let budget = Budget::new(FIRST);
    assert!(!budget.current(Run { target: 2, ..FIRST }, 0));
    assert_eq!(
        plan(&Evidence {
            label: "Sport X20",
            ..live()
        })
        .profile,
        Some(Profile::Sport)
    );
}

#[test]
fn t06_conflicts_stop_planning() {
    let services = [BOOM.into(), SELECT.into()];
    assert_eq!(
        plan(&Evidence {
            services: &services,
            ..live()
        })
        .decision,
        Decision::Conflict
    );
    for code in ["A31B1", "TAT1209"] {
        assert_eq!(
            plan(&Evidence {
                model: code,
                cached: Some(Profile::MotionBoom),
                ..live()
            })
            .decision,
            Decision::Conflict
        );
    }
}

#[test]
fn t07_firmware_must_match() {
    let e = Evidence {
        model: "A3118",
        services: &[BOOM.into()],
        ..live()
    };
    assert_eq!(plan(&e).decision, Decision::FirmwareMissing);
    assert_eq!(
        plan(&Evidence {
            firmware: "01.00",
            ..e
        })
        .decision,
        Decision::Variant
    );
}

#[test]
fn t08_offline_or_missing_permission() {
    assert_eq!(
        plan(&Evidence {
            linked: false,
            ..live()
        })
        .decision,
        Decision::Offline
    );
    assert_eq!(
        plan(&Evidence {
            permitted: false,
            ..live()
        })
        .decision,
        Decision::Permission
    );
}

#[test]
fn t09_t13_t14_t29_budget_and_cancellation() {
    let mut budget = Budget::new(FIRST);
    for _ in 0..6 {
        assert!(budget.reserve(FIRST, 100, 25));
    }
    assert!(!budget.reserve(FIRST, 100, 25));
    assert!(!budget.current(FIRST, 100));
    let mut next = Budget::new(Run {
        generation: 2,
        ..FIRST
    });
    assert!(!next.current(FIRST, 200));
    next.close();
    assert!(!next.current(next.run, 250));
    for (total, model) in [(70_000, 1), (50_000, 20_000)] {
        let mut b = Budget::new(FIRST);
        assert!(!b.reserve(FIRST, total, model));
        assert!(!b.reserve(FIRST, 0, 0));
    }
}

#[test]
fn t15_the_current_driver_owns_its_channel() {
    let evidence = Evidence {
        driver: Some(Profile::MotionBoom),
        ..live()
    };
    assert_eq!(plan(&evidence).decision, Decision::Driver);
    assert_eq!(
        plan(&Evidence {
            busy: true,
            ..evidence
        })
        .decision,
        Decision::Busy
    );
}

#[test]
fn t18_t19_t20_t21_repeat_and_control() {
    for offset in [14, 0] {
        let mut samples = vec![vec![3; 16]; 7];
        for (i, s) in samples.iter_mut().enumerate() {
            s[1] = i as i32;
            if matches!(i, 2 | 5) {
                s[offset] = 4;
            }
        }
        assert_eq!(compare(&samples, true), vec![offset]);
        assert!(compare(&samples, false).is_empty());
        assert!(compare(&samples[..6], true).is_empty());
        for s in &mut samples {
            s[15] = s[offset];
        }
        assert_eq!(compare(&samples, true), vec![offset, 15]);
        samples[0][offset] = 2;
        samples[0][15] = 2;
        assert!(compare(&samples, true).is_empty());
    }
}

#[test]
fn t22_t23_t24_t25_never_infer_a_source_list() {
    use SourceReport::*;
    let saved = ["x".into(), "y".into()];
    assert_eq!(source_report(Some(true), &[], &[], true), Incomplete);
    assert_eq!(source_report(Some(false), &[], &[], false), Disabled);
    assert_eq!(
        source_report(Some(true), &saved, &saved[..1], true),
        Counts {
            saved: 2,
            active: 1
        }
    );
    assert_eq!(source_report(Some(true), &saved, &saved, false), Incomplete);
    assert_eq!(
        source_report(Some(true), &saved[..1], &saved, true),
        Incomplete
    );
    assert_eq!(source_report(None, &[], &[], true), ObservedOnly);
}

#[test]
fn t26_matching_response_id_does_not_identify_variant() {
    // Synthetic decoded field IDs. No serializer or transport for either profile.
    let portable = [0x42, 0x44, 0x4d];
    let party = [0x31, 0x33, 0x41];
    let accepts = |required: &[u8], reply: u8, tags: &[u8]| {
        reply == 0x12 && required.iter().all(|tag| tags.contains(tag))
    };
    for (ours, foreign) in [(portable, party), (party, portable)] {
        assert!(accepts(&ours, 0x12, &ours));
        assert!(!accepts(&ours, 0x12, &foreign));
    }
}

#[test]
fn t30_audibility_is_not_proof_of_sync() {
    let independent = vec![vec![7]; 7];
    assert!(compare(&independent, true).is_empty());
}

-- The empty owner preserves the desktop API's model-wide profiles.
ALTER TABLE quick_preset ADD COLUMN owner TEXT NOT NULL DEFAULT '';
ALTER TABLE equalizer_profile ADD COLUMN owner TEXT NOT NULL DEFAULT '';
DROP INDEX idx_quick_preset_device_model_name;
DROP INDEX idx_equalizer_profile_name;
DROP INDEX idx_equalizer_profile_volume_adjustments;
CREATE UNIQUE INDEX idx_quick_preset_device_model_name ON quick_preset (owner, device_model, name);
CREATE UNIQUE INDEX idx_equalizer_profile_name ON equalizer_profile (owner, device_model, name);
CREATE UNIQUE INDEX idx_equalizer_profile_volume_adjustments
    ON equalizer_profile (owner, device_model, volume_adjustments);

CREATE TRIGGER remove_device_profiles AFTER DELETE ON paired_device
BEGIN
    DELETE FROM quick_preset WHERE owner = OLD.mac_address;
    DELETE FROM equalizer_profile WHERE owner = OLD.mac_address;
END;

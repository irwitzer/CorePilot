# Settings by model

Initial state of every [registered Rust demo](drivers.md), grouped by setting access. The driver provides the access mode. Conditional entries have an ID but no value on opening. Firmware, enabled modes and connected hardware can change availability. The tables describe the driver interface. They cannot establish hardware support or Android screen coverage.

The Sport X20 finder uses a separate command outside the settings registry. See also [UE BOOM 2](ue-boom-2.md) for Android-specific controls.

Regenerate from a complete test log using these commands.

```sh
cargo test --locked -p openscq30-lib --lib demo_inventory -- --nocapture > inventory.log
python -I -B tests/driver_inventory.py inventory.log
```

| Model | Product | Read only | Read/write | Write only | Conditional | Source list |
|---|---|---:|---:|---:|---:|---|
| [A3004](#a3004) | Soundcore Q20I | 5 | 5 | 1 | 0 | — |
| [A3005](#a3005) | Soundcore Q11i | 5 | 7 | 1 | 0 | Yes |
| [A3027](#a3027) | Soundcore Life Q35 | 5 | 7 | 1 | 0 | — |
| [A3028](#a3028) | Soundcore Q30 / Life Q30 | 5 | 7 | 1 | 0 | — |
| [A3029](#a3029) | Soundcore Life Tune | 5 | 7 | 1 | 0 | — |
| [A3030](#a3030) | Soundcore Life Tune Pro | 5 | 7 | 1 | 0 | — |
| [A3031](#a3031) | Soundcore Vortex | 10 | 8 | 1 | 0 | — |
| [A3033](#a3033) | Soundcore Life 2 Neo | 5 | 5 | 1 | 0 | — |
| [A3035](#a3035) | Soundcore Space One | 6 | 23 | 1 | 0 | Yes |
| [A3040](#a3040) | Soundcore Space Q45 | 5 | 23 | 1 | 0 | Yes |
| [A3062](#a3062) | Soundcore Space One Pro | 7 | 24 | 1 | 0 | Yes |
| [A3116](#a3116) | Soundcore Motion+ | 5 | 6 | 2 | 1 | — |
| [A3118](#a3118) | Soundcore Motion Boom | 3 | 8 | 2 | 0 | — |
| [A31B1](#a31b1) | Soundcore Select 4 Go | 3 | 7 | 1 | 0 | — |
| [A3330](#a3330) | Soundcore C30i | 9 | 19 | 2 | 0 | Yes |
| [A3388](#a3388) | Soundcore AeroClip | 9 | 13 | 2 | 0 | Yes |
| [A3876](#a3876) | Soundcore V20i | 8 | 23 | 2 | 0 | Yes |
| [A3909](#a3909) | Soundcore Liberty 2 Pro | 8 | 8 | 1 | 0 | — |
| [A3926](#a3926) | Soundcore Life Dot 2S | 10 | 10 | 2 | 0 | — |
| [A3930](#a3930) | Soundcore Liberty 2 Pro+ | 10 | 11 | 2 | 0 | — |
| [A3931](#a3931) | Soundcore Life Dot 2 NC | 10 | 15 | 2 | 0 | — |
| [A3933](#a3933) | Soundcore Life Note 3 | 11 | 19 | 2 | 0 | — |
| [A3935](#a3935) | Soundcore Life A2 NC | 10 | 15 | 2 | 0 | — |
| [A3936](#a3936) | Soundcore Space A40 | 13 | 24 | 2 | 0 | Yes |
| [A3939](#a3939) | Soundcore Life P3 | 11 | 19 | 2 | 0 | — |
| [A3944](#a3944) | Soundcore Life P2 Mini | 9 | 9 | 1 | 1 | — |
| [A3945](#a3945) | Soundcore Life Note 3S | 11 | 13 | 2 | 0 | — |
| [A3947](#a3947) | Soundcore Liberty 4 NC | 12 | 35 | 2 | 0 | — |
| [A3948](#a3948) | Soundcore A20i | 10 | 11 | 2 | 0 | — |
| [A3949](#a3949) | Soundcore P20i / P25i / R50i | 11 | 10 | 2 | 1 | — |
| [A3951](#a3951) | Soundcore Liberty Air 2 Pro | 10 | 17 | 2 | 0 | — |
| [A3952](#a3952) | Soundcore Liberty 3 Pro | 12 | 23 | 2 | 0 | — |
| [A3953](#a3953) | Soundcore Liberty 4 | 11 | 27 | 2 | 0 | Yes |
| [A3954](#a3954) | Soundcore Liberty 4 Pro | 15 | 42 | 2 | 2 | Yes |
| [A3955](#a3955) | Soundcore P40i | 13 | 31 | 2 | 0 | Yes |
| [A3957](#a3957) | Soundcore Liberty 5 | 12 | 34 | 2 | 0 | Yes |
| [A3959](#a3959) | Soundcore P30i / R50i NC | 12 | 27 | 2 | 1 | Yes |
| [A3968](#a3968) | Soundcore Sport X20 | 13 | 23 | 1 | 0 | Yes |
| [D1101](#d1101) | Soundcore C50i | 8 | 18 | 1 | 0 | Yes |
| [D1202](#d1202) | Soundcore P31i | 13 | 30 | 2 | 0 | Yes |
| [D1202C](#d1202c) | Soundcore R60i NC | 13 | 30 | 2 | 0 | Yes |
| [D1301](#d1301) | Soundcore Sleep A30 | 7 | 16 | 2 | 35 | — |
| [D1402](#d1402) | Soundcore Space 2 | 6 | 23 | 1 | 0 | Yes |
| [Development](#development) | Soundcore Development Information | 1 | 0 | 1 | 0 | — |

## A3004

Soundcore Q20I

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| soundModes | Read/write | `ambientSoundMode` |

## A3005

Soundcore Q11i

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff` |

## A3027

Soundcore Life Q35

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `wearingDetection` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode` |

## A3028

Soundcore Q30 / Life Q30

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode` |

## A3029

Soundcore Life Tune

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode` |

## A3030

Soundcore Life Tune Pro

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `wearingDetection` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode` |

## A3031

Soundcore Vortex

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `touchTone` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode` |

## A3033

Soundcore Life 2 Neo

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `wearingDetection` |

## A3035

Soundcore Space One

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read only | `singlePress` |
| buttonConfiguration | Read/write | `doublePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `transparencyModeInCycle` |
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `serialNumber` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPlayPause`, `autoPowerOff`, `ldac`, `lowBatteryPrompt`, `voicePrompt` |
| soundModes | Read only | `adaptiveNoiseCanceling` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `manualTransparency`, `noiseCancelingMode`, `windNoiseSuppression` |

## A3040

Soundcore Space Q45

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read only | `singlePress` |
| buttonConfiguration | Read/write | `doublePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `transparencyModeInCycle` |
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `serialNumber` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `ldac`, `lowBatteryPrompt`, `voicePrompt` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `manualTransparency`, `noiseCancelingMode`, `transparencyMode`, `windNoiseSuppression` |

## A3062

Soundcore Space One Pro

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read only | `singlePress` |
| buttonConfiguration | Read/write | `doublePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `transparencyModeInCycle` |
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `dolbyAudio`, `ldac`, `lowBatteryPrompt`, `sideTone`, `voicePrompt` |
| soundModes | Read only | `adaptiveNoiseCanceling` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `manualTransparency`, `noiseCancelingMode`, `windNoiseSuppression` |

## A3116

Soundcore Motion+

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `volume` |
| miscellaneous | Write only | `powerOff` |
| miscellaneous | Conditional | `voicePrompt` |

## A3118

Soundcore Motion Boom

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `serialNumber` |
| equalizer | Read/write | `bassUp`, `boomPreset`, `customEqualizerProfile`, `volumeAdjustments` |
| miscellaneous | Read/write | `autoPowerOff`, `boomPlayback`, `voicePrompt`, `volume` |
| miscellaneous | Write only | `boomRefresh`, `powerOff` |

## A31B1

Soundcore Select 4 Go

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `serialNumber` |
| equalizer | Read/write | `boomPreset`, `customEqualizerProfile`, `volumeAdjustments` |
| miscellaneous | Read/write | `autoPowerOff`, `boomPlayback`, `voicePrompt`, `volume` |
| miscellaneous | Write only | `boomRefresh` |

## A3330

Soundcore C30i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `buttonsEnabled`, `leftDoublePress`, `leftDoublePressDuringCall`, `leftLongPress`, `leftLongPressDuringCall`, `leftTriplePress`, `rightDoublePress`, `rightDoublePressDuringCall`, `rightLongPress`, `rightLongPressDuringCall`, `rightTriplePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `lowBatteryPrompt`, `touchTone` |

## A3388

Soundcore AeroClip

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `buttonsEnabled`, `leftDoublePress`, `leftTriplePress`, `rightDoublePress`, `rightTriplePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `lowBatteryPrompt`, `touchTone` |

## A3876

Soundcore V20i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| lights | Read/write | `autoLightsOffMinutes`, `lightsBrightness`, `lightsColor`, `lightsEnabled`, `lightsMode` |
| miscellaneous | Read/write | `autoPowerOff`, `gamingMode`, `voicePrompt`, `volumeBalance` |

## A3909

Soundcore Liberty 2 Pro

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `rightDoublePress`, `rightLongPress` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `isChargingLeft`, `isChargingRight`, `serialNumber` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |

## A3926

Soundcore Life Dot 2S

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |

## A3930

Soundcore Liberty 2 Pro+

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| soundModes | Read/write | `ambientSoundMode` |

## A3931

Soundcore Life Dot 2 NC

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `touchTone` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode`, `transparencyMode` |

## A3933

Soundcore Life Note 3

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `gamingMode`, `touchTone`, `wearingDetection` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode`, `transparencyMode` |

## A3935

Soundcore Life A2 NC

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `touchTone` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode`, `transparencyMode` |

## A3936

Soundcore Space A40

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `gamingMode`, `ldac`, `touchTone` |
| soundModes | Read only | `adaptiveNoiseCanceling`, `windNoiseDetected` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `noiseCancelingMode`, `transparencyMode`, `windNoiseSuppression` |

## A3939

Soundcore Life P3

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `gamingMode`, `touchTone`, `wearingDetection` |
| soundModes | Read/write | `ambientSoundMode`, `noiseCancelingMode`, `transparencyMode` |

## A3944

Soundcore Life P2 Mini

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `isChargingLeft`, `isChargingRight`, `serialNumber` |
| equalizer | Read only | `volumeAdjustments` |
| equalizer | Read/write | `presetEqualizerProfile` |
| equalizer | Conditional | `customEqualizerProfile` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `touchTone` |

## A3945

Soundcore Life Note 3S

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `gamingMode`, `touchTone`, `wearingDetection` |

## A3947

Soundcore Liberty 4 NC

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPlayPause`, `autoPowerOff`, `gamingMode`, `ldac`, `lowBatteryPrompt`, `soundLeakCompensation`, `surroundSound`, `touchLock`, `touchTone`, `wearingTone` |
| soundModes | Read only | `adaptiveNoiseCanceling` |
| soundModes | Read/write | `ambientSoundMode`, `environmentDetection`, `manualNoiseCanceling`, `noiseCancelingMode`, `transparencyMode`, `transportationMode`, `windNoiseSuppression` |

## A3948

Soundcore A20i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `touchTone` |

## A3949

Soundcore P20i / P25i / R50i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read only | `volumeAdjustments` |
| equalizer | Read/write | `presetEqualizerProfile` |
| equalizer | Conditional | `customEqualizerProfile` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `gamingMode`, `touchTone` |

## A3951

Soundcore Liberty Air 2 Pro

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `ldac`, `touchTone`, `wearingDetection` |
| soundModes | Read/write | `ambientSoundMode`, `customNoiseCanceling`, `noiseCancelingMode`, `transparencyMode` |

## A3952

Soundcore Liberty 3 Pro

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `ldac`, `touchTone`, `wearingDetection`, `wearingTone` |
| soundModes | Read only | `adaptiveNoiseCanceling` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `noiseCancelingMode`, `transparencyMode`, `windNoiseSuppression` |

## A3953

Soundcore Liberty 4

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftSinglePress`, `leftTriplePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightSinglePress`, `rightTriplePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `ambientSoundPrompt`, `autoPowerOff`, `ldac`, `lowBatteryPrompt`, `pressSensitivity`, `spatialAudio`, `spatialAudioMode`, `spatialAudioMusicMode`, `wearingDetection`, `wearingTone` |
| soundModes | Read/write | `ambientSoundMode`, `windNoiseSuppression` |

## A3954

Soundcore Liberty 4 Pro

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftSlideDown`, `leftSlideUp`, `leftTriplePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightSlideDown`, `rightSlideUp`, `rightTriplePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| case | Read/write | `atmospheric`, `caseLanguage`, `findDevice`, `remoteCamera`, `spatialAudio` |
| deviceInformation | Read only | `airPressure`, `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `caseFirmwareVersion`, `caseSerialNumber`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `easyChat`, `easyChatWaitTime`, `ldac`, `lowBatteryPrompt`, `soundLeakCompensation`, `spatialAudio`, `spatialAudioMode`, `spatialAudioMusicMode`, `wearingDetection` |
| soundModes | Read only | `windNoiseDetected` |
| soundModes | Read/write | `airplaneMode`, `ambientSoundMode`, `windNoiseSuppression` |
| soundModes | Conditional | `manualNoiseCanceling`, `manualTransparency` |

## A3955

Soundcore P40i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `immersiveExperience`, `lowBatteryPrompt`, `touchTone` |
| soundModes | Read only | `adaptiveNoiseCanceling`, `windNoiseDetected` |
| soundModes | Read/write | `ambientSoundMode`, `ancPersonalizedToEarCanal`, `manualNoiseCanceling`, `multiSceneNoiseCanceling`, `noiseCancelingMode`, `transparencyMode`, `windNoiseSuppression` |

## A3957

Soundcore Liberty 5

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `gamingMode`, `ldac`, `lowBatteryPrompt`, `soundLeakCompensation`, `touchTone`, `wearingDetection`, `wearingTone` |
| soundModes | Read only | `windNoiseDetected` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `noiseCancelingMode`, `transparencyMode`, `transportationMode`, `windNoiseSuppression` |

## A3959

Soundcore P30i / R50i NC

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress`, `transparencyModeInCycle` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `lowBatteryPrompt`, `surroundSound`, `touchTone` |
| miscellaneous | Conditional | `gamingMode` |
| soundModes | Read only | `adaptiveNoiseCanceling`, `windNoiseDetected` |
| soundModes | Read/write | `adaptiveNoiseCancelingSensitivityLevel`, `ambientSoundMode`, `manualNoiseCanceling`, `multiSceneNoiseCanceling`, `noiseCancelingMode`, `windNoiseSuppression` |

## A3968

Soundcore Sport X20

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `transparencyModeInCycle` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `surroundSound`, `touchTone` |
| soundModes | Read only | `adaptiveNoiseCanceling`, `windNoiseDetected` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `noiseCancelingMode`, `transparencyMode`, `windNoiseSuppression` |

## D1101

Soundcore C50i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `buttonsEnabled`, `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| miscellaneous | Read/write | `autoPowerOff`, `ldac`, `lowBatteryPrompt` |

## D1202

Soundcore P31i

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `ldac`, `lowBatteryPrompt`, `spatialAudio`, `spatialAudioMode`, `touchTone` |
| soundModes | Read only | `adaptiveNoiseCanceling`, `windNoiseDetected` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `multiSceneNoiseCanceling`, `noiseCancelingMode`, `realTimeAdaptiveNoiseCanceling`, `transparencyMode`, `windNoiseSuppression` |

## D1202C

Soundcore R60i NC

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read/write | `leftDoublePress`, `leftLongPress`, `leftSinglePress`, `leftTriplePress`, `rightDoublePress`, `rightLongPress`, `rightSinglePress`, `rightTriplePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `caseBatteryLevel`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `isChargingLeft`, `isChargingRight`, `serialNumber`, `twsStatus` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPowerOff`, `ldac`, `lowBatteryPrompt`, `spatialAudio`, `spatialAudioMode`, `touchTone` |
| soundModes | Read only | `adaptiveNoiseCanceling`, `windNoiseDetected` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling`, `multiSceneNoiseCanceling`, `noiseCancelingMode`, `realTimeAdaptiveNoiseCanceling`, `transparencyMode`, `windNoiseSuppression` |

## D1301

Soundcore Sleep A30

| Category | Access | Setting IDs |
|---|---|---|
| alarms | Write only | `createAlarm` |
| alarms | Conditional | `alarm1Enabled`, `alarm1Repeat`, `alarm1SnoozeDuration`, `alarm1Time`, `alarm1Volume`, `alarm1WakeUpTune`, `alarm2Enabled`, `alarm2Repeat`, `alarm2SnoozeDuration`, `alarm2Time`, `alarm2Volume`, `alarm2WakeUpTune`, `alarm3Enabled`, `alarm3Repeat`, `alarm3SnoozeDuration`, `alarm3Time`, `alarm3Volume`, `alarm3WakeUpTune`, `alarm4Enabled`, `alarm4Repeat`, `alarm4SnoozeDuration`, `alarm4Time`, `alarm4Volume`, `alarm4WakeUpTune`, `alarm5Enabled`, `alarm5Repeat`, `alarm5SnoozeDuration`, `alarm5Time`, `alarm5Volume`, `alarm5WakeUpTune`, `deleteAlarm1`, `deleteAlarm2`, `deleteAlarm3`, `deleteAlarm4`, `deleteAlarm5` |
| buttonConfiguration | Read/write | `buttonsEnabled`, `leftDoublePress`, `leftTriplePress`, `rightDoublePress`, `rightTriplePress` |
| buttonConfiguration | Write only | `resetButtonsToDefault` |
| deviceInformation | Read only | `batteryLevelLeft`, `batteryLevelRight`, `firmwareVersionLeft`, `firmwareVersionRight`, `hostDevice`, `serialNumber`, `twsStatus` |
| miscellaneous | Read/write | `autoPowerOffPrompt`, `autoStopTimer`, `autoStopTimerDuration`, `autoSwitchOnceAsleep`, `defaultListeningMode`, `incomingCallsDuringBluetoothMode`, `listeningMode`, `listeningModePrompt`, `lowBatteryPrompt`, `noiseCanceling`, `noiseCancelingPrompt` |

## D1402

Soundcore Space 2

| Category | Access | Setting IDs |
|---|---|---|
| buttonConfiguration | Read only | `singlePress` |
| buttonConfiguration | Read/write | `doublePress`, `mfbLongPress`, `noiseCancelingModeInCycle`, `normalModeInCycle`, `transparencyModeInCycle` |
| deviceInformation | Read only | `batteryLevel`, `firmwareVersion`, `isCharging`, `serialNumber` |
| dualConnections | Read/write | `dualConnections`, `dualConnectionsDevices` |
| equalizer | Read/write | `customEqualizerProfile`, `presetEqualizerProfile`, `volumeAdjustments` |
| equalizerImportExport | Read only | `exportCustomEqualizerProfilesOutput` |
| equalizerImportExport | Read/write | `exportCustomEqualizerProfiles` |
| equalizerImportExport | Write only | `importCustomEqualizerProfiles` |
| limitHighVolume | Read/write | `limitHighVolume`, `limitHighVolumeDbLimit`, `limitHighVolumeRefreshRate` |
| miscellaneous | Read/write | `autoPlayPause`, `autoPowerOff`, `heyAnkaWakeWord`, `ldac`, `lowBatteryPrompt`, `surroundSound`, `voicePrompt` |
| soundModes | Read/write | `ambientSoundMode`, `manualNoiseCanceling` |

## Development

Soundcore Development Information

| Category | Access | Setting IDs |
|---|---|---|
| deviceInformation | Read only | `stateUpdatePacket` |
| deviceInformation | Write only | `sendPacket` |

# A2DP in OwlSwitch

## Anzeige und Bedienung

Unter **Steuerung** öffnet das Codec-Kürzel im Kopfbereich den Dialog **Bluetooth-Codec**. Der Dialog ist auch bei nur einem Codec oder über die Geräteinfo erreichbar. Das hervorgehobene Kürzel zeigt den von Android gemeldeten Codec zwischen diesem Android-Gerät und dem ausgewählten Audiogerät. Die Anzeige sagt nichts über eine zweite Multipoint-Quelle aus.

Unter **Mehr → App-Einstellungen → OwlSwitch Lab** müssen **Experimentelle Funktionen** und **A2DP-Codec wechseln** aktiviert sein. Bei einer Neuinstallation sind beide eingeschaltet. Ein Tipp auf eine verfügbare Alternative fordert den Wechsel an. Die Wiedergabe kann kurz aussetzen. OwlSwitch prüft den aktuellen Zustand erneut und wartet bis zu fünf Sekunden auf den Zielcodec. Nach drei weiteren Sekunden prüft die App auf Rückfall. Sie legt keine dauerhafte Wunschliste an und sendet beim Wiederverbinden keine Codec-Anforderung.

Die Profilzeile zeigt A2DP, LE Audio, HFP/HSP und AVRCP in fester Reihenfolge, sofern die Verbindung oder ein passender Dienst bekannt ist. Hervorgehoben sind nur [von Android als verbunden gemeldete Profile](https://developer.android.com/reference/android/bluetooth/BluetoothProfile). Auch pausierte Medienverbindungen bleiben hervorgehoben. Die normale Schriftfarbe kennzeichnet bekannte Unterstützung aus dem Android-Dienstespeicher. HFP und HSP teilen sich eine Schnittstelle. Für AVRCP fehlt die öffentliche Verbindungsabfrage. Ein LE-Audio-Profil liefert keinen A2DP-Codec.

Die Auswahl stammt aus dem Status des konkreten Geräts. Beim getesteten Sport X20 meldete Android SBC und AAC. Die [FAQ zur Select 4 Go](https://service.soundcore.com/fr/article-description/Soundcore-Select-4-Go-FAQ) nennt SBC und MPEG-2 AAC-LC. Für die ursprüngliche Motion Boom A3118 ist hier keine vollständige Herstellerliste belegt. Bei der Select ist A31B1 der interne Treiberschlüssel. Angebots- und Gehäusebezeichnungen können davon abweichen.

## Frühere Messungen auf dem Galaxy Tab S6 Lite

Diese Messreihe stammt aus dem Debug-Build 2.20.0 (1037) unter Android 14. Sie dokumentiert die getestete Hardware. Die Abfrage erfolgte in den Geräteansichten. Die Android-Diagnose diente unabhängig zur Gegenprüfung. Es wurden weder gespeicherte Kopplungen entfernt noch Lautstärken geändert. Zeitangaben geben die Prüffenster an. Die exakte Funklatenz wurde nicht gemessen.

| Gerät und Zustand                        | Status lesbar | Aktiv vorher | Wählbar  | Anforderung | Rückmeldung       | Nach 3 s | Nach Wiederverbindung | Gegenprüfung                       |
| ---------------------------------------- | ------------- | ------------ | -------- | ----------- | ----------------- | -------- | --------------------- | ---------------------------------- |
| ACTON BLUETOOTH, Basis                   | Ja            | SBC          | SBC      | keine       | Anzeige           | entfällt | offen                 | Android stimmt überein             |
| Philips TAT1209, Basis                   | Ja            | SBC          | SBC      | keine       | Anzeige           | entfällt | offen                 | Android stimmt überein             |
| Motion Boom, pausiert                    | Ja            | SBC          | SBC      | keine       | Anzeige           | entfällt | offen                 | Android stimmt überein             |
| Select 4 Go 4.3.6, pausiert, 1           | Ja            | AAC          | AAC, SBC | SBC         | SBC innerhalb 5 s | SBC      | siehe 4               | Android bestätigt SBC              |
| Select 4 Go, 2                           | Ja            | SBC          | AAC, SBC | AAC         | AAC innerhalb 5 s | AAC      | siehe 4               | App                                |
| Select 4 Go, 3                           | Ja            | AAC          | AAC, SBC | SBC         | SBC innerhalb 5 s | SBC      | siehe 4               | App                                |
| Select 4 Go, 4                           | Ja            | SBC          | AAC, SBC | AAC         | AAC innerhalb 5 s | AAC      | AAC                   | Android bestätigt AAC              |
| Sport X20 01.65, Multipoint, pausiert, 1 | Ja            | AAC          | AAC, SBC | SBC         | SBC innerhalb 5 s | SBC      | siehe 4               | Android bestätigt SBC              |
| Sport X20, 2                             | Ja            | SBC          | AAC, SBC | AAC         | AAC innerhalb 5 s | AAC      | siehe 4               | App                                |
| Sport X20, 3                             | Ja            | AAC          | AAC, SBC | SBC         | SBC innerhalb 5 s | SBC      | siehe 4               | App                                |
| Sport X20, 4                             | Ja            | SBC          | AAC, SBC | AAC         | AAC innerhalb 5 s | AAC      | AAC                   | Android bestätigt AAC              |
| Select 4 Go, lautloser PCM-Datenstrom    | Ja            | AAC          | AAC, SBC | keine       | aktive Ausgabe    | entfällt | entfällt              | Android meldet nur Select spielend |
| Sport X20, lautloser PCM-Datenstrom      | Ja            | AAC          | AAC, SBC | keine       | aktive Ausgabe    | entfällt | entfällt              | Android meldet nur X20 spielend    |

Für die drei beobachteten Einzelwerte genügt eine Anzeige. Bei Select und X20 ist die manuelle Wahl auf diesem Tablet als Lab-Funktion sinnvoll. Beide Geräte behielten am Ende den Ausgangscodec. Wechsel unter hörbarer Musik und isolierte Einzelverbindungen bleiben als gesonderte Abnahme offen. Mehrere Audiogeräte waren zeitweise gleichzeitig verbunden. Spätere Versuche, ACTON, Philips und Motion Boom erneut zu verbinden, gelangen in diesem Durchlauf nicht.

## Weitere Systeme

- Das Moto G Pro mit Android 12 (API 31) erhielt das Update. Diese App-Version zeigt dort den A2DP-Status als nicht zugänglich an. Keine Umschaltung. Die Demo prüft ausschließlich die Oberfläche.
- Der Android-17-Emulator deckt die Oberfläche und die automatisierten Tests ab. Eine physische Codec-Aushandlung steht dort aus.
- Auf dem POCO blieben Bluetooth und Medien unberührt. Für einen späteren Test am echten Telefon Build und Firmware festhalten. Pro Gerät zuerst einzeln bei Wiedergabe und Pause vergleichen. Bei zwei wählbaren Codecs zwei Hin- und Rückwechsel durchführen und nach Wiederverbindung erneut ablesen. X20 zusätzlich mit Multipoint prüfen. Bis zu diesen Messungen sind Anzeige und Wechsel auf diesem Telefon offen.

## Technische Grenzen

Der Adapter in `CodecAccess.kt` trennt den öffentlichen Datentyp [BluetoothCodecStatus](https://developer.android.com/reference/android/bluetooth/BluetoothCodecStatus) vom Zugriff auf [BluetoothA2dp](https://developer.android.com/reference/android/bluetooth/BluetoothA2dp). Ab API 33 fragt er die Methoden für die aktuelle A2DP-Adresse regulär per Reflection an. Android kann den Zugriff [einschränken](https://developer.android.com/guide/app-compatibility/restrictions-non-sdk-interfaces). Es gibt keine Umgehung, keine privilegierte Berechtigung und keinen Helferdienst. Die Datenklasse allein garantiert keinen Methodenaufruf. Der Lab-Schalter erlaubt den bewussten Versuch. Das System entscheidet über die Berechtigung. Die App wertet fehlende oder gesperrte Methoden und eine unbestätigte Änderung als eigene Zustände aus.

`AudioCodec.kt` verwirft den Messzustand bei Wechsel der Adresse, A2DP-Verlust oder Wechsel der Sitzung. Die [Codec-Konfiguration](https://developer.android.com/reference/android/bluetooth/BluetoothCodecConfig) setzt weder Bitrate noch Abtastrate. `ControlsHeader.kt`, `BasicDetails.kt` und `InspectionPanel.kt` verwenden dieselbe Komponente. `CodecTest.kt` prüft fehlende Zugriffsrechte, fehlende Methode, Einzelwerte, leere und doppelte Einträge, unbestätigte Änderungen, Abbruch, Rückfall und stabile Rückmeldung.

Im Android-Buildverzeichnis wurden `gradlew :app:assembleArm64-v8aDebug :app:assembleX86_64Debug :app:testX86_64DebugUnitTest :app:assembleX86_64DebugAndroidTest :app:lintX86_64Debug` und die Instrumentierung mit `adb shell am instrument -w com.oppzippy.openscq30.debug.test/com.oppzippy.openscq30.HiltTestRunner` verwendet. Bei mehreren Geräten die Seriennummer am Testrechner explizit mit `-s` wählen. Der Diagnoseabgleich verwendet lokal gefilterte Angaben aus `dumpsys bluetooth_manager`. Keine Rohprotokolle weitergeben.

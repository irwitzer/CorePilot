# Bluetooth-Tests und Sniffing

## OwlSwitch 2.20.0

- Auf dem Galaxy Tab S6 Lite mit Android 14 den Sport X20 und die Select 4 Go bei gleichzeitig aktiven Medienverbindungen prüfen. Bei pausiertem X20 blieb die letzte bestätigte Ausgabe erhalten. Während eines digitalen Nullsignals zur Select verschwanden die X20-Aktionen. Beim anschließenden Stream zum X20 kamen sie zurück. Der minimale Dienststatus blieb unabhängig. Die [Codec-Messungen](android-codecs.md) unterscheiden ausgehandelte Werte, Auswahl und Wechsel.
- Am X20 mit Firmware 01.65 lieferte die manuelle Abfrage fünf gespeicherte und zwei verbundene Quellen. Bei der Select mit 4.3.6 wurde der Gesamtstatus über die aktive Steuerung bestätigt. Die Übersicht zeigte den separaten Android-Akkuwert von 40 Prozent. Die Rohstufe blieb in der Geräteinfo. Die Motion Boom war beim späteren Test des neuen Lesers nicht mehr erreichbar.
- Bei ACTON BLUETOOTH lieferte SDP Audioempfang und AVRCP. Der LE-Versuch blieb unvollständig. Die Philips TAT1209 meldeten außerdem HFP und SPP. Die gespeicherten Listen wurden nach dem Verbindungsverlust als Cache angezeigt. Diese Beobachtungen stützen die [Standardprofile](adding-devices.md). Sie geben keine Herstellerbefehle frei.
- Im Lab am X20 sieben Proben mit zwei lautlosen Wiedergabephasen erfassen. Bei paralleler Select-Verbindung muss jeweils nur der X20 spielen. Die App erkannte die Folge und verlangte die Gegenprobe nach Wiederverbindung. Der zweite Durchlauf nach physischer Trennung ist offen. Die Zustandsübergänge beim Wiederverbinden und bei geänderter Firmware sind automatisiert geprüft.
- Im Android-17-Emulator mit 332 dp Breite die Multipoint-Zeilen, Profilbearbeitung und Mehr überprüfen. Auf dem Moto G Pro mit Android 12 die Demo nutzen. Die RemoteViews waren im eingeklappten und aufgeklappten Zustand bedienbar. Beim Wechsel zum mittleren Ziel behielten die anderen beiden Symbole ihre Plätze. Normal und ANC ließen sich gezielt wählen. Demo beenden und optionale Schalter zurückstellen.
- Für reale Folgeprüfungen fehlen zwei oder drei gleichzeitig verbundene Audiogeräte mit vollständiger Quellensteuerung, ein reines LE-Audiogerät und ein passendes Fremdgerät mit bestätigten herstellerspezifischen Frames. Vor jeder Freigabe Firmware und Antwortformat abgleichen. Keine echten Kopplungen für Negativtests löschen.

### Messung der lokalen Geräteansicht

`InspectionTimingTest` startet in einem bereits laufenden Testprozess auf dem Galaxy Tab S6 Lite. In 30 Paaren öffnet der Test die reguläre Basisansicht für zwei abwechselnde Testeinträge, zunächst mit leerem, dann mit gefülltem Dienstspeicher. Die App startet dafür keine SDP- oder GATT-Abfragen. Das Fenster meldet den ersten an Android übergebenen Frame. Die zweite Zeit endet, sobald Compose zur Ruhe kommt. Die Berechnung verwendet den aufgerundeten Rang 29 von 30 für das 95. Perzentil. Der erste Aufruf ist enthalten.

| Zustand | Erster Frame, Median | Erster Frame, P95 | Compose ruhig, P95 | Lokaler Abgleich nach simuliertem SDP, P95 |
| --- | ---: | ---: | ---: | ---: |
| Leer | 181 ms | 248 ms | 335 ms | 0,76 ms |
| Gefüllt | 191 ms | 259,4 ms | 362 ms | 1,21 ms |

Der erste Aufruf dauerte bis zum ersten Frame 969 ms. Der Abgleich prüfte alle 60 Zuordnungen anhand aufgezeichneter Dienstkombinationen. Die Werte erfassen weder die Dauer eines Prozessstarts noch die Wartezeit auf echte Bluetooth-Antworten. Die App bezieht den Verbindungsstatus der Basisansicht aus der aufrufenden Geräteliste. Sie öffnet beim Einblenden keine zusätzlichen Android-Profilverbindungen zur Beobachtung.

Für die Verteilung mit installierter Debug- und zugehöriger Test-APK auf dem Testgerät ausführen. Die Zeilen `OwlTiming` enthalten Durchgang, gefüllten Speicher, Zeit bis zur Ruhe, Abgleich und ersten Frame in Mikrosekunden. Bei fehlender Frame-Rückmeldung bleibt das letzte Feld `null`.

```sh
adb shell am instrument -w -e class com.oppzippy.openscq30.InspectionTimingTest -e owlRounds 30 com.oppzippy.openscq30.debug.test/com.oppzippy.openscq30.HiltTestRunner
```

## OwlSwitch 2.18.0

Die Debug-Ereignisse `AUDIO_REQUEST`, `AUDIO_SETTINGS`, `AUDIO_READY` und `AUDIO_TIMEOUT` messen ab der manuellen Gerätewahl. Zeit in den Systemeinstellungen zählt mit. Der anschließende Steuerungsaufbau verwendet eine eigene Messung von `REQUEST` bis `CONNECTED`. Beide Messungen enthalten weder Gerätenamen noch Adressen.

- Auf einem Galaxy Tab unter Android 14 die OwlSwitch-Kachel über die App hinzufügen. Ohne aktive Steuerung erschienen vier gespeicherte Geräte. Beim Antippen der getrennten Motion Boom öffnete Android die Bluetooth-Einstellungen. Derselbe Weg funktionierte auf der Startseite.
- Im Android-17-Emulator im Sport-X20-Demo-Modus die Kachel öffnen, Tablet auswählen und die geschützte Verbindung prüfen. Beim Sortieren auf der Startseite müssen Vorschau und Nachbarn mitwandern. Über dem Stift muss das Ziel hervorgehoben werden und nach dem Loslassen der Namensdialog aufgehen.
- Bei aktivem Multipoint bis zu drei freie, sichtbare Quellen anbieten. Nach einem Wechsel prüfen, dass die beiden anderen Tasten ihre Position behalten. Die Geräuschsteuerung und den Dienststatus unabhängig testen. Nach dem Trennen dürfen keine veralteten Schnellaktionen bleiben.
- Noch am echten Gerät prüfen, ob Android 17 bei gültiger Companion-Zuordnung eine A2DP- oder LE-Audio-Verbindung herstellt. Ohne Zuordnung, nach verweigerter Berechtigung und bei ausgeschaltetem Bluetooth auch die Systemdialoge prüfen. Eine Telefonieverbindung allein genügt für den Medientest nicht.

## OwlSwitch 2.17.0

- In einer getrennten Testinstallation den Sport X20 über **Speichern und prüfen** in den Basismodus aufnehmen. Am Galaxy Tab S6 Lite mit aktiver Telefonieverbindung ohne A2DP lieferte SDP sieben Kennungen. Fünf davon waren bekannt (SPP, HSP, A2DP Sink, AVRCP, HFP). Die Mediensteuerung blieb gesperrt. Abbrechen während einer erneuten Abfrage wurde geprüft.
- Bei den gekoppelten, getrennten Philips TAT1209 zeigte Android vier gespeicherte Dienste. Die Anzeige muss diese als Cache kennzeichnen, das generische In-Ear-Bild verwenden und auf die Verbindung warten.
- Mit einem LE-Audiogerät separat testen. Gerätewerte mit einer unabhängigen Anzeige vergleichen. Deskriptoren und private Merkmale müssen unverändert bleiben. Verbindung während der Abfrage lösen, den Dialog schließen und erneut öffnen. Keine Livewerte aus der vorherigen Sitzung übernehmen. Dieser Hardwaretest steht noch aus.
- [Prüfkatalog und Treiberentwicklung](adding-devices.md) erklären die Grenzen und den Testaufbau.

## OwlSwitch 2.15.0

- [Select 4 Go](select-4-go.md) mit der originalen Kurve und [Motion Boom](motion-boom.md) mit zwei Quellen prüfen. Nach Ausgabewechsel auf dem Tablet beide Richtungen prüfen. Der PC-Helfer darf ohne passende Ausgabe oder bei mehreren aktiven Playern keinen Player starten.
- 247 Rust-Tests, 27 JVM-Tests, 29 Instrumentierungstests und 39 synthetische Wireshark-Pakete bestanden. Android 17 im Emulator, Android 14 auf dem Galaxy Tablet und Android 12 auf dem Moto G Pro.
- Je vier Kaltstarts mit `am start -W -S` im Debug-Build, TotalTime in ms. Samsung SM-P619 2408, 1997, 1928, 1895. Moto G Pro 2583, 2514, 2528, 2548. Vorversion 2.13.1 auf dem Moto 3317, 2528, 2548, 2541. Median 1962,5 ms auf dem Tablet und 2538 ms auf dem Moto gegenüber 2544,5 ms zuvor. Die kleine Stichprobe zeigt keine belastbare Beschleunigung. Die Zeit bis zur vollständigen Bluetooth-Synchronisation wurde damit nicht gemessen.

## OwlSwitch 2.14.0

- [Motion Boom A3118 mit Firmware 00.55](motion-boom.md) mit zwei verbundenen Audioquellen prüfen. Lokale Übernahme mit pausiertem Player wiederholen. Bei anderer Medienausgabe muss die Übernahme gesperrt bleiben.
- Timer, EQ, BassUp, Ansagen und Lautstärke nach dem Wechsel zurücklesen. Ausschalten abbrechen und Verbindung prüfen. Nur bei erreichbarer Einschalttaste wirklich ausschalten.

## OwlSwitch 2.13.1

- Zwei aktive Quellen ohne Pin prüfen. Die letzte Verbindung separat von der Wiedergabe betrachten. Ohne gesicherte Nutzung nachfragen. Beim Trennen des Steuergeräts können Rückmeldung und Folgebefehl ausbleiben.
- Beim Ziehen auf die bereits aktive Quelle darf keine Trennung erfolgen. Kurz antippen trennt ausdrücklich. Pin nach bestätigter Trennung prüfen. Ausgeblendete Quellen zählen mit. Abbrechen im Löschdialog darf die Reihenfolge nicht ändern.
- Basisgerät bei mehreren Ausgängen, Routenwechsel, fehlender Bluetooth-Freigabe und ausbleibender SDP-Antwort prüfen. Kein Schreibbefehl beim Dienstetest. Die App startet den Kopplungsmodus nicht automatisch.
- Nur im isolierten Testprofil zurücksetzen. Vor dem Import Version, Prüfsumme, Geräte und Profile prüfen. Ordnerfreigabe entziehen, wöchentliche Sicherung und erneute Freigabe prüfen. Bei Gerätewechsel Bluetooth-Kopplungen separat herstellen.

## Wireshark für Android-HCI-Dateien

Das passive Lua-Plugin in `tools/wireshark/plugins/soundcore.lua` wertet die von Wireshark bereitgestellten Nutzdaten aus. Es sendet keine Befehle. Es verwendet `data.data` bei RFCOMM und `btatt.value` bei ATT. Bereits von anderen Protokollen vollständig beanspruchte Daten oder verschlüsselte Inhalte können unsichtbar bleiben. Die Protokollspalte kann weiterhin RFCOMM oder ATT zeigen. Über den Anzeigefilter `soundcore` suchen.

- `soundcore.command == 0x0b01` zeigt Multipoint-Anfragen und Antworten. `soundcore.part` und `soundcore.parts` geben die Reihenfolge der Listenteile an. `soundcore.peer`, `soundcore.peer_name` und `soundcore.connected` enthalten private Daten.
- `soundcore.command == 0x0b83` bezeichnet das Vergessen einer Quelle. Trennen verwendet `0x0b81`. Modellabhängige Bedeutungen immer durch Vergleich kontrollierter Aktionen prüfen.
- `soundcore.unknown == 1` zeigt neue Befehle mit bekannter Signatur. `soundcore.invalid || soundcore.incomplete || soundcore.mismatch` findet auffällige Frames. Bei fehlender Prüfsumme wie beim A3116 die Soundcore-Einstellung „Expect checksum suffix“ abschalten. Im Zweifel Rohdaten behalten.
- Das Plugin erkennt die beiden bekannten Fünf-Byte-Präfixe. Teilstücke ab vollständigem Präfix werden nur innerhalb einer gerichteten RFCOMM-Verbindung zusammengesetzt. Der Pufferspeicher ist begrenzt auf 32 offene Nachrichten bis je 16 KiB, weniger als 512 Frames Abstand und 128 Einträge für erneutes Auslesen. ATT-Werte werden separat behandelt. Keine Zuordnung allein aus Zeitnähe ableiten.
- Test mit installiertem Plugin aus Repo über `python -I -B tools/wireshark/check.py <Pfad-zu-tshark.exe>`. Die synthetische Datei entsteht im temporären Verzeichnis. Sie enthält keine echte Gerätekommunikation.

## Offene Leitfrage

Unter welchen Bedingungen kann ein gekoppeltes Smartphone die Medienverbindung zum Sport X20 anfordern, wenn gerade ein anderes Gerät verbunden ist? Getrennt nachweisen, wer den Vorgang auslöst und wer ihn bestätigt.

| Weg | Erfolgskriterium |
| --- | --- |
| Android → Bluetooth → X20 | Das Android-Medienprofil A2DP zeigt den richtigen X20 und eine kurze Hörprobe kommt dort an. |
| OwlSwitch → gespeicherter X20 | Die Steuerverbindung antwortet auf eine Zustandsabfrage. Das allein bestätigt kein Audio. |
| OwlSwitch → Multipoint → Telefon | Der X20 meldet das Telefon als aktive Quelle. Zusätzlich A2DP und Hörprobe am Telefon prüfen. |
| OwlSwitch ohne Steuerverbindung | Prüfen, ob Android eine öffentliche, vom Benutzer auslösbare Audioauswahl anbietet. Kein Erfolg allein aufgrund von Kopplung oder einer geöffneten Systemseite. |

Ein Gerät kann A2DP melden, während Musik pausiert oder eine andere Quelle spielt. Ein fehlender Berechtigungsdialog, eine leere Liste während des Verbindungsaufbaus oder ein unlesbares Profil gelten nicht als Messung.

## Bisher beobachtet

- Das Telefon war zeitweise über Android erst nach Abschalten von Bluetooth am Tablet wieder verbindbar. Ob ein zweiter Platz belegt war, blieb offen. Zwei gleichartige Kopfhörer hatten unterschiedliche lokale Namen.
- Möglich waren sowohl eine bedienbare App mit nur dem Tablet als sichtbarer Quelle als auch Android-Audio ohne aktive App-Steuerung. Beim Wiederöffnen blieb früher die Anzeige „Keine Verbindung“.
- Wechsel zwischen Tablet und PC gelangen teilweise sofort. Bei ausgeschaltetem Ziel scheiterte auch die Rückkehr zum vorherigen Gerät. Ein erneuter Versuch startete danach mit nur einer Quelle.
- Der Kopfhörerton blieb bei deaktiviertem App-Ton hörbar. Ein gesonderter Firmwareton ist plausibel. Gegenprobe ohne OwlSwitch steht aus.
- Der verfügbare Protokollausschnitt enthält eine Aktualisierung der Quellenliste und eine Profilaktivierung ohne ausgewählte Werte. Er belegt keinen vollständigen Wechsel. Grafikpuffer- und Pfadwarnungen getrennt mit einer Bildzeitmessung prüfen.

## Nächster Gerätetest

Vor jedem Lauf notieren, welcher physische X20 benutzt wird. Für Berichte neutrale Kürzel für Telefon, Tablet, PC, ausgeschalteten PC und Lautsprecher verwenden. Gerät, Firmware, Android-Version, Berechtigungen, Multipoint, App-Zustand, Audioausgabe, freie Plätze, Stecknadel und letzte funktionierende Quelle erfassen.

1. Mit null, einer und zwei aktiven Quellen beginnen. Jeweils Multipoint aus und an testen, soweit möglich. Tablet zunächst eingeschaltet lassen. Erst danach als eigene Gegenprobe ausschalten. Je Weg aus der Tabelle dreimal testen.
2. App geschlossen, offen und nach Rückkehr aus den Android-Einstellungen prüfen. Automatik ein und aus, manuellen Abbruch, fehlende Berechtigung und zwei gleichnamige X20 einbeziehen. Kein automatischer Wechsel aus einer laufenden Sitzung.
3. Tablet → PC → Tablet, danach jeweils zum ausgeschalteten Ziel. Wiederholen mit Rückkehr an und aus. Während der Rückkehr eine dritte Quelle verbinden. Nie eine unerwartet aktive Quelle trennen. Nach Fehlschlag einmal „Erneut versuchen“ ausführen und die frühere Quelle prüfen.
4. Steuerverbindung bei aktiviertem Tablet-Audio und fehlendem Telefon-Audio prüfen. ANC, Transparenz und Normal abfragen und ändern. In Android kontrollieren, wohin Audio tatsächlich geht. Prüfen, ob die App beim Verlust der Steuerung veraltete Daten zeigt.
5. Mit Lautsprecher und Kopfhörer gleichzeitig testen. Modellwechsel, getrennte Einstellungen, Profile pro Modell, gleichartige Geräte, Benachrichtigung, Lautstärke und Systemton prüfen. Gemeinsame Tastenbelegung links und rechts am X20 auslesen.
6. Überinstallation mit unveränderter Paketkennung und Signatur ohne Datenlöschung. Vorher und nachher Sprache, Design, Akzent, Hintergrund, Startreiter, Geräte, Namen, Reihenfolge, Stecknadel, Automatik, Rückkehr, Profile und Benachrichtigungsplätze vergleichen.

## Messung und Datenschutz

Unter **Mehr → App-Einstellungen → Diagnose** direkt nach dem Versuch das gefilterte Protokoll kopieren. Pro Lauf Startzeit, Ziel, wahrgenommenen Ton, tatsächliche Audioausgabe und Ergebnis notieren. OwlSwitchBT vergibt getrennte IDs für die Sitzung und jeden Wechsel. Für die Wechseldauer nur Zeitdifferenzen derselben Wechsel-ID auswerten. PEERS_UPDATED gehört zur Sitzung. Bei fehlender oder fragmentarischer Quellenliste darf kein Folgebefehl eine Verbindung verdrängen.

Erwartete Abfolge bei belegtem Platz: RELEASING → SLOT_FREE → CONNECTING_PEER → SWITCH_CONFIRMED. Beim Fehlschlag je nach Zustand RESTORING und gegebenenfalls RESTORED. SETTINGS_SENT ist keine Verbindungsbestätigung. Vor einer Änderung der Wartezeiten prüfen, ob eine verspätete Antwort eintrifft, ein anderer Platz belegt wurde oder die Steuerverbindung abbrach.

Nur bei offenen Fragen mit Einwilligung auf eigenen Testgeräten eine kurze [Android-HCI-Aufzeichnung](capture-bluetooth-logs.md) anfertigen. Nur für den einzelnen Versuch aktivieren, danach deaktivieren. Keine Rohdaten, Geräteadressen, Seriennummern oder persönlichen Namen ins Repository oder in die Synchronisation übernehmen. Ergebnis als anonymisierte Zeile ergänzen.

| Lauf | Vorher | Aktion | A2DP / Hörprobe | Steuerung / Quellen | Dauer | Ton / Rückkehr | Befund |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 30 reguläre Wechsel | Tablet fixiert, zweite Quelle aktiv | Alle 12 Richtungen zwischen zwei Telefonen und zwei Rechnern | Keine einzelne Hörprobe je Lauf | 30 bestätigte Zielpaare | Median 2,62 s, Spanne 1,59–6,15 s | Keine Rückkehr nötig | Davon 14 direkte Wechsel zwischen Rechner A und Telefon B, alle bestätigt |
| 2 | Rechner A | Telefon B bei vermutlich deaktiviertem Bluetooth | Keine Hörprobe | Nur Tablet übrig | 16,81 s | Rückkehr nach 9,80 s gestartet, nach 7,01 s unbestätigt | Zweiter Platz blieb frei |
| 3 | Nur Tablet | Rechner A direkt erneut gewählt | Keine Hörprobe | Ziel bestätigt | 2,11 s | Manueller Versuch 8,36 s nach Abbruch | Rechner war wieder erreichbar |
| 11 | Telefon A | Telefon B im Umfeld der Bluetooth-Aktivierung | Keine Hörprobe | Telefon B bestätigt | 12,73 s | Rückkehr zu A bereits nach 9,91 s eingeleitet | Späte Bestätigung oder selbstständige Verbindung möglich |

Messbasis sind 33 Aktionen am Sport X20 mit einem fixierten Android-14-Tablet. Die beiden Sonderwechsel und der manuelle Neuaufbau sind separat ausgewiesen. Zeiten ab RELEASING beziehungsweise CONNECTING_PEER bei freiem Platz. Bei den 30 regulären Wechseln dauerte die Freigabe 0,31–0,91 s und die anschließende Zielphase 1,18–5,85 s. Die sechs kürzer getakteten Wechsel über die Übersicht hatten 4,07–4,86 s Pause nach Bestätigung. Schnelle Mehrfachtipps während eines laufenden Wechsels wurden nicht getestet.

Nächster Vergleich mit kontrolliertem Ein- und Ausschaltzeitpunkt des zweiten Telefons. Vor der Rückkehr die Quellen neu abfragen, späte Bestätigungen berücksichtigen und höchstens eine verzögerte Wiederholung bei weiterhin freiem Platz gegen das heutige Verhalten testen. Die Messung belegt keinen generellen Bedarf für längere Wartezeiten.

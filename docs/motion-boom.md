# Soundcore Motion Boom (A3118)

## Medienausgabe und Quellenwechsel

Das Lautsprechersymbol unter **Steuerung** oder **Geräte** öffnet die Android-Medienauswahl. **Wiedergabe hier starten** startet den bereitstehenden lokalen Player nach der Pause der bisherigen Quelle. Auf dem SM-P619 meldete Android bei zwei verbundenen Boxen zwei A2DP-Ausgänge. Der inaktive Ausgang trug den Modellnamen des Tablets. Für diesen Samsung-Fall prüft die App zusätzlich die einzelne gewählte Systemroute, den Gerätenamen und die Zieladresse. Bei Mehrdeutigkeit bleibt die Übernahme gesperrt. Beide Richtungen der Android-Ausgabeauswahl zwischen Motion Boom und Select 4 Go wurden ohne Neustart geprüft.

**Name** speichert eine Merkhilfe pro Lautsprecher. **Wiedergabe freigeben** pausiert die Wiedergabe. Anschließend auf der anderen Quelle starten. Die Namen kommen hier aus dem lokalen Speicher. Auch die neuen Gegenproben mit 0B02, 0121, 020B und 0B01 lieferten bei funktionierendem 0106 keine Quellenliste der Motion Boom.

### Frühere Versuche mit einem Windows-Player

Im Labor ließ sich ein bereits geöffneter Player über eine separate ADB-Verbindung fortsetzen. Dieser Versuch erforderte zusätzliche Software auf dem PC. Die Android-App allein kann der Box keine entfernte Quelle vorgeben.

Getestet mit Firmware 00.55, Galaxy Tab SM-P619 unter Android 14 und einem Windows-PC. Beide Audioverbindungen waren gleichzeitig aktiv. Die Soundcore-App bot keine Quellenliste an. [Soundcore führt A3118 als multipointfähig](https://service.soundcore.com/article-description/soundcore-Speakers-with-Multifunction-Feature?urlName=soundcore-Speakers-with-Multifunction-Feature).

## Übernahme der Wiedergabe

1. Beide Quellen über Bluetooth verbinden. Auf dem Tablet die Motion Boom als einzige Medienausgabe wählen und einen lokalen Player mit pausiertem Titel bereithalten.
2. Während der PC spielt, in OwlSwitch **Wiedergabe hier starten** wählen. OwlSwitch prüft die lokale Ausgabe und den Wiedergabestatus, pausiert die bisherige Quelle über die Box, wartet auf den Statuswechsel und startet den lokalen Player. Die App prüft lokale Aktivität und das Wiedergabeflag der Box.
3. Für die Gegenrichtung die Wiedergabe am Tablet pausieren und den Player am PC starten. Die Bluetooth-Verbindungen bleiben bestehen.

Zwei Übernahmen von Windows MediaPlayer (WinRT) zu VLC auf dem Tablet gelangen. Bei der Wiederholung pausierte der Windows-Player bei 3280 ms. VLC lief von 12444 auf 14693 ms weiter. Im HCI-Mitschnitt lag die erste Statusantwort bei 1001,483 s, die Medientaste bei 1001,549 s, die bestätigte Pause bei 1002,089 s und der erneut aktive Status bei 1003,483 s. Die rund zwei Sekunden enthalten die Prüfzeiten der App. Die akustische Umschaltzeit wurde nicht gemessen. In Gegenrichtung blieb VLC bei 16942 ms stehen, der Windows-Player lief von 968 auf 2510 ms weiter.

**Grenze** — Das Wiedergabeflag enthält keinen Quellennamen. Nach Aufbau des Steuerkanals blieb die Sport-X20-Abfrage `0B01` dreimal je 1,4 s ohne Antwort. Dazwischen antwortete `0106`. Es gibt bislang keinen Beleg für eine abrufbare Geräteliste, eine direkte Zielwahl oder gezieltes Trennen und Löschen anderer Quellen. Keine unbestätigten Schreibbefehle anderer Modelle übernehmen. Die getestete Übernahme arbeitet mit zwei bereits verbundenen Quellen. Bei belegtem RFCOMM-Kanal half das Schließen der Hersteller-App.

## Messaufbau und Paketformat

Soundcore-App mit A3118MainActivity, vollständige Android-HCI-Aufzeichnung über Fehlerbericht und lokalen ADB-Tunnel, Wireshark/TShark 5.0.1, dazu unabhängige RFCOMM-Abfragen vom PC. Die temporären Rohdaten enthalten Gerätekennungen und wurden nach Auswertung entfernt. Für A3118 in Wireshark die Soundcore-Einstellung Motion Boom aktivieren oder TShark mit `-o soundcore.motion_boom:TRUE` starten. Bei gemischten Mitschnitten zuerst die passende Verbindung isolieren. Andere Modelle belegen dieselben Nummern anders.

Bluetooth Classic, SDP-Dienst `0cf12d31-fac3-4553-bd80-d6832e7b3118`. Kanal 3 und DLCI 6 im Versuch. Die App verwendet die UUID. Auf das Präfix `08 ee 00 00 00` zur Box bzw. `09 ff 00 00 01` von der Box folgen zwei Befehlsbytes in Lesereihenfolge, die Gesamtlänge als UInt16 Little Endian, Nutzdaten und die Summe aller vorigen Bytes modulo 256. Die Gesamtlänge schließt zehn Bytes Rahmen ein.

Statusabfrage `08 ee 00 00 00 01 06 0a 00 07`. Die Antwort hat 48 Bytes. Alle folgenden Positionen zählen ab dem ersten Nutzbyte bei null.

| Position | Bedeutung                                                                      |
| -------- | ------------------------------------------------------------------------------ |
| 0        | Akkustufe, beobachtet 3. Keine belastbare Prozentumrechnung                    |
| 1        | 00, Bedeutung offen                                                            |
| 2        | BassUp, 0 oder 1                                                               |
| 3        | EQ-Profil                                                                      |
| 4–12     | Neun benutzerdefinierte EQ-Werte                                               |
| 13       | Wiedergabe, 0 pausiert oder 1 aktiv                                            |
| 14       | Lautstärke, 19 bis 21 geprüft. Obergrenze 31 aus der Reglerposition abgeleitet |
| 15       | Sprachansagen, 0 oder 1                                                        |
| 16       | Timerindex                                                                     |
| 17–21    | Firmware als ASCII, hier 00.55                                                 |
| 22–37    | Seriennummer, hier ausgelassen                                                 |

## Befehlsübersicht

| Code             | Nutzdaten und Befund                                                                                            |
| ---------------- | --------------------------------------------------------------------------------------------------------------- |
| 0106             | Gesamtstatus wie oben                                                                                           |
| 0102, 0103, 0104 | Einzelantworten passend zu Akkustufe, Byte 1 und EQ mit neun Bändern                                            |
| 0108, 0109, 010A | Einzelantworten für Wiedergabe, Lautstärke und BassUp                                                           |
| 0182             | Profil 00 Signature, 01 Voice, 02 Treble oder 03 Balanced mit neun Nullbytes. FE mit neun Bandwerten für Custom |
| 0183             | Sprachansagen aus oder ein mit 00 oder 01                                                                       |
| 0184             | 00, 01, 02, 03 entsprechen 5, 10, 30, 60 Minuten. Alle vier geprüft                                             |
| 0187             | Medientaste. Die Hersteller-App sendet 01 für Start und 00 für Pause. Gegenprobe unten                          |
| 0188             | Lautstärkestufe als Byte                                                                                        |
| 0189             | Ausschalten ohne Nutzdaten. Mit Hersteller-App gemessen, in OwlSwitch Dialog geöffnet und abgebrochen           |
| 018A             | BassUp aus oder ein mit 00 oder 01                                                                              |
| 0401             | 38 weitere Bytes, stabil im Versuch, keine identifizierte Quelladresse. Bedeutung offen                         |
| 0101, 0105, 0B01 | Keine verwertbare Antwort im Versuch                                                                            |

EQ-Frequenzen in Hz sind 80, 150, 300, 600, 1200, 2500, 5000, 9000 und 13000. Kodierung als 80 + 10 × dB mit ±8 dB. Bei 600 Hz ergaben −0,9 dB den Wert 47 hex und +0,2 dB den Wert 52 hex. Neutral ist 50 hex. Im eigenen Profil ist BassUp wie in der Hersteller-App gesperrt.

Reguläre Änderungen ergaben eine leere Bestätigung unter derselben Nummer. Der Zustand lässt sich über 0106 prüfen. Bei 0187 löste 00 im Ruhezustand AVRCP Play (44 hex) und 01 bei laufender Wiedergabe Pause (46 hex) aus. Deshalb vor dem Umschalten neu lesen und den Tastendruck nie blind wiederholen.

Ausschalten mit `08 ee 00 00 00 01 89 0a 00 8a` führte nach rund 225 ms zur Trennung am Tablet ohne reguläre Bestätigung. Auch der PC verlor die Verbindung. Nach dem Einschalten waren beide Verbindungen wieder da. OwlSwitch las Signature, BassUp und Sprachansagen aktiv, Stufe 21 und Timer 60 Minuten zurück.

Andere Firmwarestände, Laden, vollständige Akkuskala, Stereo mit zweiter Box, Firmwaretransfer und weitere undokumentierte Funktionen sind nicht verifiziert. Diese Befunde beschreiben die gemessene Implementierung.

## Kopplungsmodus

Im Test für 3.4.3 lieferte die Box 38 Bytes Status für `0106`. Auf `0B01` und `0B85` kam keine Antwort. Das Motorola fand die Box schon vor dem Versuch und auch danach. Um einen Wechsel in den Kopplungsmodus nachzuweisen, fehlt ein Vergleich mit der physischen Bluetooth-Taste bei einem freien Quellenplatz.

## Steuerung und Trennung ab 3.4.6

Am Galaxy Tab mit Android 14 und Motorola mit Android 12 ließ sich die Steuerung über das Reglersymbol in beide Richtungen übergeben. Die Medienverbindungen blieben dabei bestehen. Die getrennte Aktion „Alle Bluetooth-Quellen trennen“ unter Geräteinfo sendet einmal `0181` ohne Nutzdaten. Im Test mit Firmware 00.55 verloren beide Android-Geräte die Verbindung. Das normale Kettensymbol verwendet diesen Befehl deshalb nie.

Die Hersteller-App zeigte bei diesem Modell automatische Abschaltung nach 5, 10, 30 oder 60 Minuten und einen Standby-Hinweis für Netzbetrieb. Ein Wecker oder ein zeitgesteuerter Fernstart ließ sich nicht belegen.

Auf dem Tablet bestätigte der Android-Routencontroller direkte Wechsel zwischen Motion Boom, Select 4 Go und Tablet. Bei einem stummen, durchlaufenden Medienstream wechselte der A2DP-Wiedergabestatus in beide Richtungen zwischen den Lautsprechern. Einzelne Android-Anzeigen wie der zuletzt gemeldete Bluetooth-Name und die Ausgabeadresse des Audiostreams konnten davon abweichen. Ein akustischer Vergleich steht aus.

## Steuerungsübernahme ab 3.4.8

Auf dem Galaxy Tab S6 Lite (Android 14) mit Soundcore 5.0.50 funktionierte der Wechsel zwischen beiden Apps auf demselben Tablet. Beim ersten lokalen Verbindungsversuch meldete Android einen bereits offenen RFCOMM-Kanal. Das Tablet schloss ihn und Soundcore versuchte den Aufbau rund 210 ms später erneut. Ein eigener Soundcore-Befehl zur Freigabe war dabei nicht zu sehen.

Bei ausdrücklich angeforderter Steuerung kann OwlSwitch nach fehlgeschlagenem Öffnen einmal mit einem neuen Socket nach 250 ms wiederholen. Auf dem Tablet gelang der Wechsel von Soundcore zu OwlSwitch mit einem Tipp. Das Öffnen dauerte dabei rund 730 ms einschließlich des ersten Versuchs. Eine Antwort auf die Statusabfrage 0106 bestätigte den Zugriff. Dieser Zeitwert gilt für den einzelnen Versuch.

Im Gegenversuch mit zwei aktiven Medienverbindungen blieb die Motion Boom unter Kontrolle von OwlSwitch auf dem Motorola. Die Original-App auf dem Tablet bekam keine nutzbare Steuerungsverbindung. BassUp ließ sich am Motorola aus- und wieder einschalten. Nach Freigabe und erneutem Verbindungsaufbau funktionierte die Original-App. In Gegenrichtung scheiterte OwlSwitch auf dem Motorola bei aktiver Soundcore-Sitzung am Tablet. Die lokale Wiederholung garantiert keine Fernübernahme. Ein Vergleich mit zwei Original-Apps und kontrolliert nachgewiesener aktiver erster Sitzung bleibt offen.

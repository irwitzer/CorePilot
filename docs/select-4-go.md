# Soundcore Select 4 Go

## Inbetriebnahme und Grenzen

Auf dem Samsung SM-P619 mit Android 14 wurde die bereits gekoppelte Box zunächst nur von Android erkannt. Nach dem Update der Soundcore-App aus Google Play von 3.6.1 auf 5.0.50 erschien die Select 4 Go in der automatischen Suche. Die App wurde für die unabhängigen Protokolltests geschlossen. OwlSwitch hat die Box anschließend über die Geräteauswahl als eigenes Modell hinzugefügt. Das violett-gelbe Produktbild ist eine generierte Illustration nach der Gerätedarstellung der Hersteller-App.

Die [Anleitung von Soundcore](https://support.soundcore.com/s/articlemanual?pn=A31X1) führt die Select 4 Go unter A31X1. Der interne OwlSwitch-Schlüssel `SoundcoreA31B1` bezeichnet hier das gemessene Bluetooth-Profil mit dem Dienstsuffix 31b1. Er ist kein Nachweis für eine bestimmte aufgedruckte Artikelnummer. [Soundcore nennt zwei Versionen und zwei gleichzeitige Bluetooth-Verbindungen](https://service.soundcore.com/article-description/Soundcore-Select-4-Go-FAQ?urlName=Soundcore-Select-4-Go-FAQ). Geprüft wurde die vorliegende Box mit Firmware 4.3.6.

Das Lautsprechersymbol unter **Steuerung** oder **Geräte** öffnet die Android-Medienauswahl. Nach Auswahl dieser Box ist **Hier übernehmen** verfügbar. Ohne lokalen Player fordert OwlSwitch zum Start der Musik auf. Der Name der anderen Quelle ist eine lokale Merkhilfe. **Freigeben** pausiert die bisherige Wiedergabe. Die andere Quelle muss selbst starten. Die Select 4 Go war nur mit dem Tablet verbunden. Für eine zweite Kopplung nennt der Hersteller einen Druck auf die Bluetooth-Taste.

## Gleichzeitige App-Steuerung

Am Tablet war eine Steuerverbindung zur Select 4 Go aktiv. Auf einem zweiten Android-Gerät öffnete sich der RFCOMM-Kanal bei vier Versuchen in 156–293 ms. Die Statusabfrage scheiterte jeweils nach insgesamt 6,20–6,35 s. Nach dem Beenden der steuernden App auf dem Tablet erreichte das zweite Gerät den Zustand „Audio und Steuerung verbunden“ in 373 ms. Die Audiokopplungen blieben erhalten. Das spricht für einen Konflikt bei gleichzeitiger Steuerung. Eine feste Grenze für alle Firmwarevarianten lässt sich daraus nicht ableiten.

Beim Gegentest mit OwlSwitch 2.19 und aktiver Steuerung am Telefon scheiterte die Modellsteuerung am Tablet nach 6,8 s. Auf dem Tablet blieb die Basisansicht mit Funktionsprüfung und erneutem Verbindungsversuch verfügbar. Das Telefon konnte die Box weiterhin steuern.

## Messaufbau

Android-HCI über einen temporären lokalen ADB-Tunnel, TShark 5.0.1, Soundcore 5.0.50, eine zeitweilige Android-Testanwendung für gezielte RFCOMM-Befehle und danach OwlSwitch selbst. Die Aufzeichnung wurde auf 30.241 vollständige HCI-Datensätze begrenzt. Das beim Beenden angefangene letzte Paket wurde verworfen. 74 vollständige Statusauswertungen ergaben Firmware 4.3.6. Der Test lief ohne Ausschalten, Rücksetzen, Aufheben der Kopplung oder Firmwarewechsel.

Wireshark-Einstellung **Select 4 Go** oder `-o soundcore.select_go:TRUE` nur für passende Verbindungen aktivieren. Bei gleichzeitig aktivierter Motion-Boom-Option hat Select 4 Go Vorrang. Der Decoder erkennt auch vollständige kurze RFCOMM-UIH-Rahmen bei bereits laufenden Verbindungen ohne aufgezeichneten Kanalaufbau. Steuerdaten in einer gemischten Aufzeichnung vor der Interpretation nach Verbindung trennen.

## Protokoll

Bluetooth Classic mit RFCOMM über den Dienst `0cf12d31-fac3-4553-bd80-d6832e7b31b1`. Das Rahmenformat entspricht dem [Aufbau der Motion Boom](motion-boom.md). Die Befehlsnummern unterscheiden sich. Für den Gesamtstatus sendet OwlSwitch `08 ee 00 00 00 01 01 0a 00 02`. Die Antwort enthält 64 Nutzbytes und 10 Rahmenbytes.

| Offset ab null | Bedeutung                                                                            |
| -------------- | ------------------------------------------------------------------------------------ |
| 0              | Lautstärke, 17 bis 19 im Versuch. App-Skala bis 31 aus der Reglerstellung abgeleitet |
| 1              | Akkustufe, auch über 0103 gelesen. Anzeige in fünf Segmenten          |
| 2              | 00, Bedeutung offen                                                                  |
| 3              | Wiedergabe 0 oder 1, mit VLC geprüft                                                 |
| 4              | Hinweiston aus oder ein                                                              |
| 5, 6           | Timer aktiviert und zuletzt gewählter Zeitindex                                      |
| 7–11           | ASCII-Firmware 4.3.6                                                                 |
| 12–27          | Seriennummer, ausgelassen                                                            |
| 28–32          | Bedeutung offen                                                                      |
| 33             | Aktives Klangprofil                                                                  |
| 34–60          | Neun Dreiergruppen mit Verstärkung und zwei unverändert übernommenen Parametern      |
| 61–63          | FE 01 FF im Versuch, Bedeutung offen                                                 |

| Code                               | Befund                                                                                                                                       |
| ---------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| 0101                               | Gesamtstatus. 020B lieferte im Versuch ebenfalls 64 Bytes                                                                                    |
| 0102, 0104                         | Je zwei Nullbytes ohne gesicherte Zuordnung                                                                                                  |
| 0103                               | Akkustufe als einzelnes Byte                                                                                                                 |
| 0186                               | Zwei Bytes für Aktivierung und Index. 00, 01, 02, 03 entsprechen 5, 10, 20, 60 Minuten. Ausschalten der Automatik behält den Zeitindex       |
| 0188                               | Lautstärke als Byte, danach Meldung 0109                                                                                                     |
| 0190                               | Hinweiston 00 oder 01                                                                                                                        |
| 0191                               | Medientaste mit 00. Senden bei Wiedergabe pausiert, erneutes Senden startet. Status vor dem Umschalten neu lesen                             |
| 0121                               | Asynchrone Wiedergabemeldung mit 00 oder 01                                                                                                  |
| 028B                               | 00 Signature, 01 Ausgewogen, 02 Höhen, 03 Bass Boost, FE eigene Kurve                                                                        |
| 0288                               | FE, 16-Bit-Bandmaske Big Endian, Verstärkung, zwei weitere Bandparameter                                                                     |
| 0B01                               | Keine verwertbare Quellenliste in drei unabhängigen Durchläufen. 0B02 war eine separate Ein-Byte-Meldung, kein Beleg für eine Quellenkennung |
| 0106, 0108, 0109, 0110, 0121, 0401 | Auf explizite Leseversuche leere Antworten, auch bei Nummern mit asynchronen Meldungen                                                       |
| 0501, 0581                         | Beim Öffnen der Hersteller-App beobachtet. Keine Umsetzung von Firmwarefunktionen                                                            |

Neun Bänder in Hz mit 80, 150, 300, 600, 1200, 2500, 5000, 9800 und 20000. Band i verwendet die Maske 1 verschoben um i Bits, beginnend bei 0. Die Verstärkung ist 120 + 10 × dB mit ±6 dB. Bei 600 Hz wechselte der Wert von 60 auf 70 und zurück, bei 20 kHz von 180 auf 173 und zurück. Die Hersteller-App sendete für 600 Hz bei −5 dB die Nutzdaten `fe 00 08 46 07 14`. Alle neun Einzelmasken wurden mit den ursprünglichen Werten bestätigt. OwlSwitch verändert nur abweichende Bänder und liest den Gesamtstatus nach.

Die Box bestätigte Änderungen mit dem jeweiligen Code ohne Nutzdaten. Empfangene Datenblöcke können mehrere einzelne Rahmen enthalten. Ein erfolgreiches Schreiben oder eine leere Antwort allein belegt keine Funktion.

## Abschlusszustand und offene Tests

Signature aktiv, ursprüngliche eigene Kurve erhalten, Lautstärke 19, Hinweiston aus, automatische Abschaltung aktiv bei 60 Minuten. Tablet-Ausgabe wieder Select 4 Go. Temporäre Test-App, Hörprobe, Tunnel und lokale Rohmitschnitte entfernt. Die vorher eingerichtete vollständige HCI-Protokollierung auf dem Tablet blieb aktiv.

Nicht verifiziert sind andere Firmwarestände, Akkuskala beim Laden, ein direkter Quellenwechsel anhand einer Gerätekennung, die zweite Kopplung der Select 4 Go, Stereo mit zweiter Box und ein Ausschaltbefehl. Die App bietet für dieses Modell keinen ungetesteten Ausschaltbefehl an.

## Anzeige in OwlSwitch

Beim Vergleich auf dem Tablet lieferte die Box mit Firmware 4.3.6 dreimal die Stufe 5. Die Soundcore-App zeigte fünf gefüllte Segmente und Android meldete 100 %. OwlSwitch verwendet den Android-Prozentwert, sofern er verfügbar ist. Sonst erscheint die gemeldete Stufe auf einer Skala mit fünf Segmenten in der Akkuanzeige und unter Akku & Details. Die Schwellen für Zwischenstufen sind nicht vermessen.

Unter Klang sind die vier festen Profile und die eigene Neunbandkurve verfügbar. Die Hersteller-App zeigte ein Einschaltsymbol auf der Seite der verbundenen Box. Im Menü „Weitere Einstellungen“ erschien keine Liste von Quellengeräten. Das Symbol allein bestätigt weder einen Befehl für OwlSwitch noch Fernstart aus dem ausgeschalteten Zustand.

## Kopplungsmodus

Im Test für 3.4.3 lieferte die Box 64 Bytes Status für `0101`, keine Liste für `0B01` und `00` für `0B85`. Das Motorola fand die Box weder vor noch nach dem Befehl. Damit ist kein Wechsel in den Kopplungsmodus belegt. Für den Vergleich fehlen die physische Bluetooth-Taste bei einem freien Quellenplatz und für den Stereo-Test eine zweite kompatible Box.

## Bluetooth-Trennung ab 3.4.6

Die Hersteller-App sendete bei „Verbindung abbrechen“ an Firmware 4.5.6 den Befehl `0193` ohne Nutzdaten. Die Box bestätigte ihn ohne Nutzdaten und trennte die Tablet-Verbindung. Beim späteren Test mit gleichzeitig über A2DP verbundenem POCO X7 Pro und Galaxy Tab bestätigte die Box den Befehl vom Tablet und trennte beide Quellen. Das POCO protokollierte die Trennung durch das entfernte Gerät. Ab 3.4.9 trägt die getrennte Aktion in der Geräteinfo die Bezeichnung „Alle Bluetooth-Quellen trennen“. Sie ist bordeauxrot hervorgehoben. Die lokale Kette sendet diesen Befehl nie.

## Steuerungswechsel ab 3.4.8

Auf dem Galaxy Tab mit Android 14 konnte OwlSwitch bei einem ausdrücklichen Übernahmeversuch die lokale Soundcore-Sitzung ablösen. Der zweite Verbindungsaufbau gelang etwa 470 ms nach Beginn des ersten. Die Box antwortete mehrfach auf die Statusabfrage 0101.

Während OwlSwitch auf einem anderen Telefon den Select 4 Go steuerte, öffnete die Hersteller-App am Tablet zwar ebenfalls RFCOMM, erhielt aber zweimal keine Antwort auf 0101. Nach Freigabe der ersten Sitzung musste die zweite Verbindung neu geöffnet werden. Erst dann antwortete die Box. Eine erfolgreiche Socket-Verbindung allein belegt daher keine Gerätesteuerung.

## Steuerung mehrerer Geräte ab 3.61

Das Galaxy Tab SM-P619 hielt zwei Sport X20 und eine Select 4 Go gleichzeitig unter Steuerung. Android erlaubte an diesem Tablet zwei Audioverbindungen. Der Wechsel zwischen den drei Bedienoberflächen ließ die anderen Steuerkanäle bestehen.

Für Firmware 4.3.6 wurde die Statusabfrage `0101` je dreimal vor, während und nach einer A2DP-Verbindung zum Tablet wiederholt. In den neun Antworten mit 64 Byte Nutzdaten änderte sich nur das Akkufeld an Offset 1 von 3 auf 4. Nach dem Trennen blieb es auf 4. Aus diesen Daten ist keine Liste aktiver oder früherer Quellen ableitbar. Ein Fernschaltbefehl ist weiterhin unbelegt.

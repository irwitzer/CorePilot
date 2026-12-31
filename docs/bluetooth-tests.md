# Bluetooth-Tests und Sniffing

## Offene Leitfrage

Unter welchen Bedingungen kann ein gekoppeltes Smartphone die Medienverbindung zum Sport X20 anfordern, wenn gerade ein anderes Gerät verbunden ist? Getrennt nachweisen, wer den Vorgang auslöst und wer ihn bestätigt.

| Weg | Erfolgskriterium |
| --- | --- |
| Android → Bluetooth → X20 | Das Android-Medienprofil A2DP zeigt den richtigen X20 und eine kurze Hörprobe kommt dort an. |
| CorePilot → gespeicherter X20 | Die Steuerverbindung antwortet auf eine Zustandsabfrage. Das allein bestätigt kein Audio. |
| CorePilot → Multipoint → Telefon | Der X20 meldet das Telefon als aktive Quelle. Zusätzlich A2DP und Hörprobe am Telefon prüfen. |
| CorePilot ohne Steuerverbindung | Prüfen, ob Android eine öffentliche, vom Benutzer auslösbare Audioauswahl anbietet. Kein Erfolg allein aufgrund von Kopplung oder einer geöffneten Systemseite. |

Ein Gerät kann A2DP melden, während Musik pausiert oder eine andere Quelle spielt. Ein fehlender Berechtigungsdialog, eine leere Liste während des Verbindungsaufbaus oder ein unlesbares Profil gelten nicht als Messung.

## Bisher beobachtet

- Das Telefon war zeitweise über Android erst nach Abschalten von Bluetooth am Tablet wieder verbindbar. Ob ein zweiter Platz belegt war, blieb offen. Zwei gleichartige Kopfhörer hatten unterschiedliche lokale Namen.
- Möglich waren sowohl eine bedienbare App mit nur dem Tablet als sichtbarer Quelle als auch Android-Audio ohne aktive App-Steuerung. Beim Wiederöffnen blieb früher die Anzeige „Keine Verbindung“.
- Wechsel zwischen Tablet und PC gelangen teilweise sofort. Bei ausgeschaltetem Ziel scheiterte auch die Rückkehr zum vorherigen Gerät. Ein erneuter Versuch startete danach mit nur einer Quelle.
- Der Kopfhörerton blieb bei deaktiviertem App-Ton hörbar. Ein gesonderter Firmwareton ist plausibel. Gegenprobe ohne CorePilot steht aus.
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

Unter **Mehr → App-Einstellungen → Diagnose** direkt nach dem Versuch das gefilterte Protokoll kopieren. Pro Lauf Startzeit, Ziel, wahrgenommenen Ton, tatsächliche Audioausgabe und Ergebnis notieren. Bei CorePilotBT ist id die Sitzung und ms die Zeit seit Beginn der Ablaufmessung. Für die Wechseldauer nur Differenzen derselben Sitzung auswerten.

Erwartete Abfolge bei belegtem Platz: RELEASING → SLOT_FREE → CONNECTING_PEER → SWITCH_CONFIRMED. Beim Fehlschlag je nach Zustand RESTORING und gegebenenfalls RESTORED. SETTINGS_SENT ist keine Verbindungsbestätigung. Vor einer Änderung der Wartezeiten prüfen, ob eine verspätete Antwort eintrifft, ein anderer Platz belegt wurde oder die Steuerverbindung abbrach.

Nur bei offenen Fragen mit Einwilligung auf eigenen Testgeräten eine kurze [Android-HCI-Aufzeichnung](capture-bluetooth-logs.md) anfertigen. Nur für den einzelnen Versuch aktivieren, danach deaktivieren. Keine Rohdaten, Geräteadressen, Seriennummern oder persönlichen Namen ins Repository oder in die Synchronisation übernehmen. Ergebnis als anonymisierte Zeile ergänzen.

| Lauf | Vorher | Aktion | A2DP / Hörprobe | Steuerung / Quellen | Dauer | Ton / Rückkehr | Befund |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Ausstehend | | | | | | | |

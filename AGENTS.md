# Arbeitsregeln für OwlSwitch

Vor jedem Auftrag diese Datei und den lokalen Codex-Master unter `../../01_General/CODEX-MASTER.md` lesen. Fehlenden Zugriff melden. Es gilt der aktuelle Auftrag vor den Projektregeln vor dem Master.

- Nur Repo ist Git-Stamm. Der Entwicklungszweig ist `main`. Vor Änderungen Git-Status und Index prüfen. Fremde Arbeit bewahren.
- Je Auftrag einen eigenen Arbeitsordner unter ../CodexWork verwenden. ../Local nur lesen, ausgenommen die ShadowAssets-Pflege laut Master. Backup und Release nur auf Auftrag.
- Vor Abschluss den [Projektcheck](docs/build-android.md#checks) und die betroffenen Tests ausführen. Dokumentation aktuell halten.
- Für ../TestApp gilt der Abschnitt TestApp des Masters. Die Ersteinrichtung ersetzt keine Updatefunktion. Vor der ersten Produktinstallation die Start- und Installationslogik auf die tatsächliche Anwendung abstimmen und die Drei-Slot-Regeln umsetzen.
- Bei abgeschlossenen App-Änderungen die geprüften Projektdateien committen und den aktuellen Entwicklungszweig auf GitHub zu origin pushen. Remote-Stand prüfen. Die getestete App auf dem Galaxy-Tablet und nach Möglichkeit dem Motorola aktualisieren. Bei reiner Planung oder Analyse entfallen diese Schritte.
- Vor jeder Verteilung eines geänderten Android-Builds versionCode und versionName erhöhen. Die sichtbare Versionsnummer hat genau einen Punkt und zwei Nachkommastellen. Ab 3.50 folgt 3.51 bis 3.99, danach 4.01. Die vollständige Version inklusive führender Null anzeigen. Identische APKs behalten beim Verteilen auf weitere Geräte ihre Version.

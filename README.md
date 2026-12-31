# CorePilot

Lokale Entwicklungsumgebung für CorePilot. Der Projektcheck prüft die Einrichtung. Produktfunktionen und Technologie sind noch offen.

## Einrichtung unter Windows

Git und Python ab 3.10 als python.exe im Suchpfad bereitstellen. In Codex diesen Ordner Repo als primär wählen. Den übergeordneten Projektordner und 01_General für die Arbeit mit dem [Master](../../01_General/CODEX-MASTER.md) einbinden.

Bei einem neuen Checkout die sechs Projektbereiche gemäß Master und Local/ShadowAssets samt Galerie-Starter anlegen. Im Repo einmal ausführen:

```powershell
python -I -B tools/setup.py
```

Der Befehl richtet den Projektcheck in einer leeren TestApp ein. Er überschreibt keine Installation. Die Verknüpfung im Projektordner lässt sich nach einem Umzug mit `python -I -B tools/setup.py --shortcut` erneuern.

## Start und Prüfung

Im Projektordner **CorePilot Test** doppelklicken. Der Starter liest TestApp/active.json. Ein erfolgreicher Durchlauf bestätigt die Verzeichnisstruktur, die Projektdateien und den Git-Stamm. Für einen automatisierten Lauf im Repo:

```powershell
python -I -B tests/check.py
python -I -B ../TestApp/launcher.py
```

Quellcode liegt künftig unter src, wiederverwendbare Prüfungen unter tests und Hilfsprogramme unter tools. Die [Shadow Gallery](../Local/ShadowAssets/Shadow%20Gallery.exe) öffnet das lokale Grafikarchiv im Standardbrowser.

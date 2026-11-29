# Gesamtergebnisse der NIU-Firmwareforschung – 29.11.2026

Diese Sammlung veröffentlicht die bisherigen Ergebnisse zu 300X-Firmware,
NIU-Serverabruf, 300P-Suche, Dekodierung und Rückkodierung sowie den Untersuchungen
zu Bootloaderprüfung, Bluetooth-Readback und öffentlichen Flashdumps.

**Nachgewiesen:** Die originale 300X-DE-Datei KBE38D05 wurde direkt vom NIU-Server
geladen und stimmt mit dem vorhandenen Archiv überein. Für DE, EU und US sind
Dekodierung und bytegenaue Originalrekonstruktion geprüft. Gleich lange Änderungen
lassen sich mit neu berechneter beobachteter Vorspann-Wortsumme experimentell kodieren.

**Nicht nachgewiesen:** Annahme geänderter Firmware durch den Fahrzeug-Bootloader.
Es wurde weder eine eigenständige 300P-Firmware noch ein passender vollständiger
300X-Bootloader-/Flashdump gewonnen. Alle Arbeiten am Fahrzeug in dieser Recherche
blieben ohne Firmwareübertragung, Update oder Änderung von Fahrzeugeinstellungen.

## Downloads

- [Release mit allen neuen Ergebnissen, Gesamtpaket und Capture-APK](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/releases/tag/niu-research-2026-11-29-r1)
- [Vollständiges Gesamtpaket einschließlich Capture-APK](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/releases/download/niu-research-2026-11-29-r1/NIU_Gesamtergebnisse_2026-11-29.zip)
- [NIU OTA Capture APK](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/releases/download/niu-research-2026-11-29-r1/NIU_Patch_OTA_Capture.apk)
- [Separates 300X-Codec-Paket mit Originalen und dekodierten Nutzdaten](../../300X/decoded/NIU_300X_Analysepaket_2026-11-29.zip)

Die relativen Repository-Verweise gehen vom Stamm des Git-Checkouts aus. Das
Gesamtpaket enthält den vollständigen aktuellen Repository-Dateistand ohne
Git-Metadaten und zusätzlich die Capture-APK. Frühere Zwischenpakete sind als
historische Ergebnisse beziehungsweise durch ihren finalen Nachfolgestand vertreten;
dieselben Originaldateien werden nicht als neue Firmwarefunde gezählt.

## Inhalt und Anleitung

| Thema | Einstieg |
|---|---|
| Firmwarevergleich, Motorregler und regionale Grenzen | [Firmwarevergleich](../../docs/firmware-comparison.md), [Geschwindigkeitsbegrenzung](../../docs/speed-limits.md) |
| Dekodieren und Rückkodieren einschließlich beobachteter Vorspann-Wortsumme | [Codec-Anleitung](../../docs/firmware-codec.md), [Werkzeuge](../../analysis/scripts/) |
| Originalabruf bei NIU | [Erfolgreicher Abrufweg](ota/historical/NIU_Firmwaresuche_2026-11-26/Abrufweg.txt), [Klartextvorlage](ota/historical/NIU_Firmwaresuche_2026-11-26/Erfolgreiche_Klartextanfrage_DE.json) |
| 300P-Quellen und Belegstärke | [Quellen mit Nachweisstatus](ota/historical/NIU_300P_Originalversionen_2026-11-26/Quellen_und_Nachweisstatus.json) |
| 300P-Abfrage ohne Fahrzeugkennung | [Prüfergebnis](ota/historical/NIU_300P_Abfrage_2026-11-29/Pruefergebnis.json), [Serverantwort](ota/historical/NIU_300P_Abfrage_2026-11-29/Originalantwort_ohne_SN.json) |
| 45 erfasste Serverantworten mit Kontexten und Ergebnissen | [Anonymisierte Capture-Daten](ota/captures/) |
| Bootloader-/Paketannahmeprüfung | [Offline-Bericht](bootloader/offline/Ergebnis.md), [maschinenlesbare Ergebnisse](bootloader/offline/Offline-Ergebnisse.json) |
| Auslesen über Bluetooth oder NIU-App | [Readback-Untersuchung](bootloader/readback/Auslesen-ohne-Update.md) |
| Öffentliche Suche nach Bootloader- oder Flashdump | [Suchbericht](bootloader/dump-hunt/Suchbericht.md), [Suchbegriffe](bootloader/dump-hunt/Suchbegriffe.md) |
| Capture-APK und geprüfte Grenzen | [Capture-Anleitung](capture/README.md), [neue Offline-Verifikation](capture/publication-verification.json) |
| Eigene Hilfsquellen und Tests | [Reproduktionsquellen](reproduction/) |
| Nicht zum 300X passender BIN-Kandidat | [Abgelehnte Kandidaten](rejected-candidates/README.md) |
| Herkunft und Datenschutzbearbeitung | [Veröffentlichungsmanifest](publication-manifest.json), [Anonymisierung](PRIVACY.md) |

Für den Serverabruf ist ein eigenes angemeldetes NIU-Konto mit dem ausgewählten
gebundenen Fahrzeug erforderlich. Die veröffentlichte JSON-Vorlage ist kein
anonym nutzbarer Downloadindex und enthält keine Zugangsdaten. Der originale
NIU-Client übernimmt Anmeldung und Anfragekodierung.

Die ohne SN gesendete 300P-Abfrage mit KBE13P01/KBE13D05 erhielt HTTP 200 und
NIU-Status 1306 („Diese SN ist nicht angebunden“). Die Gegenprobe mit dem eigenen
gebundenen 300X lieferte weiterhin die bekannte DE-OTA-Datei. Das beweist weder
eine globale Nichtexistenz von 300P-Firmware noch eine bestätigte Kompatibilität
des 300X-Images mit einem 300P.

## Historische Berichte richtig lesen

Dateien unter `ota/historical/` dokumentieren den damaligen Wissensstand. Frühe
Berichte nennen noch unbekannte Hardware- oder 300P-Versionen; spätere Dateien
ergänzen die Quellen und Versuche. Maßgeblich für die Zusammenfassung ist dieser
Index mit den zuletzt gewonnenen Ergebnissen. Im historischen Capture-Prüfbericht
sind einzelne Live-Test-Flags noch vom anfänglichen Buildstand; die neue
Verifikation dokumentiert ausschließlich die erneut ausgeführten Offline-Prüfungen.

Die 45 Capture-Verzeichnisse sind Aufnahmen, keine 45 unabhängigen Firmwarefunde.
43 davon besitzen einen zusätzlichen Anfragekontext. Eine leere Updateanzeige in
der Capture-App kann durch die absichtlich geleerten Updateangebote entstehen;
entscheidend ist die gespeicherte Serverantwort. Drei alternative SDK-GET-Antworten
liegen nur hinter dem Parser vor; ihre ursprünglichen HTTP-Statuswerte sind nicht belegt.

## Reproduktion

Die bereits vorhandenen Analysewerkzeuge sind unter `analysis/scripts/` enthalten.
Die neuen Workflowquellen unter `reproduction/work/` bewahren ihre ursprüngliche
Workspace-Struktur. Für ihre erneute Ausführung werden die im Quelltext erwarteten
lokalen Eingaben und Werkzeuge benötigt; sie sind keine vollständig eigenständige
Ein-Klick-Umgebung. Insbesondere wird die vollständige offizielle Basis-APK samt
Dekompilat nicht erneut verteilt. Die relevanten CRC-Methoden sind als Textbeleg enthalten.

Die Capture-Quellen benötigen JDK, Android-SDK/D8 und die angegebenen Java-JARs,
eine berechtigt beschaffte passende Basis-APK sowie einen eigenen Signaturschlüssel.
Private Schlüssel und Passwortdateien sind nicht enthalten. Ein eigener neuer
Schlüssel kann die mit dem bisherigen Projektschlüssel installierte APK nicht
als gewöhnliches App-Update ersetzen.

Keine der Offline-Analysen ersetzt den fehlenden tatsächlichen Bootloader-Prüfcode.

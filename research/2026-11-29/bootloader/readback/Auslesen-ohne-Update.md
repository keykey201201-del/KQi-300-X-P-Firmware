# Lässt sich der 300X-Bootloader über Bluetooth oder die NIU-App auslesen?

Stand: 29.11.2026. Grundlage: lokal gespeicherte unveränderte NIU-App 5.12.2,
deren BLE-SDK und Protokoll-/Felddefinitionen. Für diese Untersuchung wurde
keine Verbindung zum Scooter hergestellt und kein Fahrzeugbefehl gesendet.

**Ergebnis: In den untersuchten Pfaden gibt es keinen belegten, unverändernden
Befehl zum Auslesen des Bootloadercodes oder beliebiger Flashbereiche. Deshalb
wurde kein Ausleseversuch mit unbekannten Befehlen am Fahrzeug durchgeführt.**

Das ist ein begrenztes Ergebnis der Codeprüfung, kein Beweis, dass die Hardware
grundsätzlich niemals über Bluetooth ausgelesen werden könnte. Ein undokumentierter
Befehl könnte existieren; seine Existenz und seine Nebenwirkungen sind hier nicht belegt.

## Was geprüft wurde

1. Alle sieben DEX-Dateien der Original-App wurden auf relevante Zeichenfolgen
   untersucht. Verweise auf normales Lesen, Fahrzeugversionen und OTA sind
   vorhanden. Ein expliziter Bootloader-/Flash-Dump-Befehl wurde nicht gefunden.
   Treffer wie Android-Bootstrapping, Kamera-Blitz und Arbeitsspeicherdiagnostik
   von Bibliotheken sind keine Funktionen zum Lesen des Scooter-Controllers.
2. Die beiden BLE-Feldtabellen `b1.a` und `b1.b` wurden geprüft. Sie enthalten
   261 beziehungsweise 165 deklarierte benannte String-Felder. Darunter sind
   etwa `foc_mode`, `foc_sn`, `foc_app_soft_version` und `foc_hard_version`.
   Treffer für Boot/Flash/Memory beziehen sich ausschließlich auf die drei
   Neustartzähler `db_reboot_cnt`, `db_module_reboot_cnt` und `ecu_bt_reboot_count`.
   Diese Zähler sind kein Bootloaderinhalt und keine Bootloader-Version.
3. Die generische BLE-Lesefunktion wurde verfolgt: Ein `protocol.m`-Objekt
   enthält eine Liste benannter `protocol.e`-Felder. `ble.n0.p` kodiert im
   Lesezweig deren Feldkennungen. Das ist kein nachgewiesenes Schema
   „CPU-Startadresse plus Länge“, mit dem beliebige Speicherbereiche angefordert
   werden könnten. Eine frei gewählte Kennung wäre weiterhin eine unbekannte
   Feldanforderung, kein belegter Speicherlesebefehl.
4. Die normalen Versionsabfragen `read.ota.ver` und `read.ota.ver2` wurden zu
   ihren Feldlisten verfolgt. Sie liefern Versions-/Hardwarekennungen, keine
   Firmware- oder Bootloaderbytes. Ein vorhandener Versionsstring stellt
   keinen Auslesezugriff auf das dahinterliegende Programm dar.
5. Der bereits analysierte OTA-Pfad `ble.m0` liest eine Datei auf dem Handy,
   überträgt ihre Länge und Daten und wertet die CRC-Antwort aus. Eine dortige
   Rückrichtung zum Herunterladen des installierten Controllerprogramms wurde
   nicht identifiziert. Ein „OTA starten und danach abbrechen“ wäre kein
   nachgewiesener unverändernder Lesevorgang und wurde nicht versucht.
6. Die APK-Assets und die BLE-SDK-Quellen wurden auf zusätzliche Bootloader-/
   Speicherlesepfade geprüft. Kein entsprechendes Artefakt oder eine solche
   benannte Funktion wurde gefunden. Native Bibliotheken wurden nicht als
   umfassend vollständig analysiert behandelt; das negative Ergebnis der
   Java-/Protokollprüfung wird dadurch nicht zu einem universellen Ausschluss.

## Welche Aktionen unterschieden werden müssen

| Aktion | Aussage aus dem geprüften Code | In dieser Untersuchung ausgeführt? |
|---|---|---|
| Normale Versions-/Statusabfrage | Bekannter Metadaten-Lesepfad; liefert keinen Bootloaderdump. | Nein, kein zusätzlicher Erkenntnisgewinn für den Dump. |
| Benannte generische Feldabfrage | Liefert vom Controller implementierte Felder; kein belegter beliebiger Speicherzugriff. | Nur statisch geprüft. |
| Custom-/Raw-Befehl | Das SDK kann benutzerdefinierte Befehle transportieren. Damit sind Bedeutung und Nebenwirkungen am Zielgerät nicht festgelegt. | Nicht gesendet. |
| Unbekannte Kennungen durchprobieren | Keine Grundlage für die Zusicherung, dass sie unverändernd sind. | Nicht durchgeführt. |
| OTA-/Bootloader-Modus aktivieren | Updatepfad beziehungsweise Zustandsänderung; kein belegter erforderlicher reiner Lesevorgang. | Nicht durchgeführt. |
| Bootloaderbytes herunterladen | Kein hierfür geeigneter, als unverändernd belegter Befehl gefunden. | Nicht durchgeführt. |

Ein GATT-Write auf der Transportebene kann zwar einen normalen Lesebefehl
transportieren. Entscheidend ist die Bedeutung des Nutzbefehls. Allein ein
Methodenname wie `read` oder eine SDK-Möglichkeit, rohe Bytes zu senden, genügt
nicht zum Nachweis, dass ein unbekannter Fahrzeugbefehl nur liest.

## Schlussfolgerung für deinen 300X

Mit den bisher belegten Funktionen der NIU-App lässt sich der benötigte
Bootloadercode nicht auslesen. Es wurde deshalb auch kein Bootloaderdump
gewonnen. Ein vorhandenes, zum Controller passendes Dump-Artefakt oder eine
Dokumentation eines tatsächlich unverändernden Speicherlesebefehls wäre die
fehlende Grundlage für eine weitergehende Prüfung. Die hier vorliegende
App-/Protokollanalyse liefert diese Grundlage noch nicht.

Es wurden **null Scooterbefehle** gesendet, kein Update gestartet, kein
Bootloader-/Servicemodus aktiviert und keine Firmware oder Einstellung verändert.
An der installierten Handy-App und am GitHub-Repository wurde ebenfalls nichts geändert.

## Belege

- `Readback-Ergebnisse.json`: Felderinventar, Quelldatei-Hashes und genaue Zeilenverweise.
- `DEX-Lesepfad-Strings.json`: gefiltertes Inventar der Zeichenfolgen aus allen sieben DEX-Dateien.
- Lokale Originalquellen unter `work/bootloader-research/original-5.12.2/`.
- Reproduktion: `python work/bootloader-research/readback_audit.py` und
  `python work/bootloader-research/dex_readback_scan.py`, jeweils aus dem NIU-Workspace.

Als öffentlicher Anknüpfungspunkt wurde erneut das
[KQi1-Forschungsprojekt](https://github.com/bryanjonas/ScooterHacking) geprüft.
Es dokumentiert Metadaten-/Registerlesen und nennt einen physischen SWD-Dump
als offenen Ansatz. Das andere Modell liefert keinen Beleg für einen
Bootloader-Lesebefehl des 300X über Bluetooth.

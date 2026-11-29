# NIU KQi 300X: Offline-Untersuchung der Updateannahme

Stand: 29.11.2026. Untersucht wurden die drei vorhandenen 300X-FOC-Dateien und
die unveränderte offizielle Android-App 5.12.2. Es wurden keine Befehle an den
Scooter gesendet, kein Update gestartet und keine Fahrzeugdaten verändert.

**Ergebnis: Die bekannte Nutzdatenkodierung, die beobachtete Vorspann-Wortsumme
und die Transport-CRC lassen sich für geänderte Dateien neu berechnen. Dass der
Fahrzeug-Bootloader eine solche Datei annimmt, ist weiterhin nicht bewiesen.
Eine weitere konkrete Bootloader-Paketprüfung konnte mit dem verfügbaren
Material nicht identifiziert werden.**

## Was jetzt zusätzlich belegt ist

| Ebene | Beobachtung | Bedeutung für neu kodierte Firmware |
|---|---|---|
| Dateibehandlung in der App | `SkateOtaActivity.w2` prüft die URL sowie bei vorhandenen Dateien die Länge gegen die Angebotsgröße; der Download-Callback prüft ebenfalls die Länge. | Die unveränderte Größe von 29.696 Byte erfüllt diese lokale Größenbedingung. Das ist keine vollständige App- oder Fahrzeugfreigabe. |
| Dateiladen im SDK | `com.niu.blesdk.ble.m0.I` liest die ganze Datei in einen Bytepuffer und verwendet diesen für CRC und Übertragung. | Auch der 1.024-Byte-Vorspann wird in die Transportprüfung einbezogen. Er wird auf diesem Ladepfad nicht durch unseren dekodierten Nutzdatenpuffer ersetzt. |
| Transportprüfung | Für den verwendeten Standard-CRC-Typ ruft das SDK `k0.a.f` auf: Initialwert 0xFFFF, tabellengesteuerte CRC16 mit übergebenem Polynom, ohne abschließendes XOR. | Der CRC-Wert lässt sich auch für eine geänderte BIN lokal berechnen. Er ist keine geheime Herstellerfreigabe. |
| Geräteadresse und CRC-Auswahl | Der normale FOC-Pfad verwendet über `carble.d.L` die Updateadresse `21`. `carble.d.M` liefert dafür je nach Fahrzeugflag 0xE38A oder 0xA001 als CRC-Polynom. | Beide Varianten wurden offline geprüft. Welcher Zweig zur Laufzeit am Fahrzeug verwendet wird, wurde in dieser Untersuchung nicht neu abgefragt. |
| Antwortprüfung | Der SDK-Parser prüft Rahmen, Geräteadresse, Befehl und Ergebnis. Im klassischen CRC-Antwortzweig wird `<Adresse>0300` als Erfolg erkannt; ein anderes CRC-Ergebnis erzeugt Fehler `1103`. | Es gibt eine ausdrückliche Ergebnisentscheidung des Fahrzeugpfads. Die App enthält nicht automatisch den Code, der diese Entscheidung im Fahrzeug trifft. |
| Kryptografische Freigabe | In den untersuchten Datei-/FOC-Ladepfaden wurden keine direkten Aufrufe einer Standard-RSA-/ECDSA-Signaturprüfung und keine direkte MD5-Verifikation gefunden. | Das beweist nicht, dass im Fahrzeug oder in einem anderen Pfad keine weitere Prüfung existiert. Die frühere allgemeine Aussage, man müsse lediglich die MD5 der Updatebeschreibung anpassen, ist kein belegter Annahmenachweis. |

Das SDK unterstützt zusätzlich andere Prüfsummentypen, darunter eine einfache
16-Bit-Bytesumme und CRC32. Der nachvollzogene `SkateOtaActivity.x2`-Aufruf erzeugt
die OTA-Parameter mit dem Standardtyp 0, also dem oben untersuchten CRC16-Zweig.
Diese Untersuchung stellt keine universelle Spezifikation aller NIU-OTA-Varianten dar.

## Durchgeführte Offline-Tests

Die drei CRC-Methoden `f`, `e` und `k` wurden direkt aus dem Smali der Original-App
eingelesen und in einem kleinen, begrenzten Interpreter ausgeführt. Dieser
unterstützt ausschließlich die dafür benötigten Ganzzahl-, Array- und
Sprungbefehle. Es wurde weder die Android-App am Handy gestartet noch ein
Bootloader emuliert. Eine unabhängige bitweise CRC-Implementierung dient als
Gegenprüfung; der bekannte CRC16/MODBUS-Test `123456789 -> 0x4B37` besteht ebenfalls.

Geprüft wurden drei Kontroll-Eingaben mit beiden Polynomen sowie alle drei
Originaldateien und je eine ausschließlich im PC-Speicher geänderte Datei mit
beiden Polynomen. Alle 18 Vergleiche zwischen Interpreter und unabhängiger
CRC-Berechnung stimmen überein. Die Änderung betrifft je ein Bit bei
Nutzdatenoffset `0x300`; sie ist ein mathematischer Test und keine für den
Fahrbetrieb ausgewählte Änderung. Geänderte BIN-Dateien wurden nicht gespeichert
oder bereitgestellt.

| Region | CRC16 0xA001 Original / Teständerung | CRC16 0xE38A Original / Teständerung |
|---|---|---|
| DE | FFE0 / 3E26 | DECE / C1D8 |
| EU | 3792 / 4CF2 | 81FB / 92B3 |
| US | EF84 / E22F | 04D8 / 796A |

Für jede Region wurden außerdem folgende Punkte geprüft:

- Die neu kodierten Bytes dekodieren exakt zur übergebenen Änderung.
- Die aktualisierte Wortsumme entspricht den geänderten Nutzdaten.
- Eine geänderte Datei mit dem alten Vorspann fällt im beobachteten Wortsummenmodell durch.
- Die ursprüngliche MD5 stimmt nach der Änderung nicht mehr; die neue MD5 ist berechenbar.
- Größe und FF-Auffüllung bleiben erhalten.

Dieses Wortsummenmodell wurde aus den Originaldateien rekonstruiert. Es ist
**nicht** der ausgeführte Original-Prüfcode des Fahrzeug-Bootloaders. Eine
Erfolgsmeldung dieses Modells kann deshalb keine Fahrzeugannahme bestätigen.

## Suche nach dem eigentlichen Bootloader

Die vorhandenen 300X-Nutzdaten beginnen mit einer konsistenten ARM-Vektortabelle.
Der Resetvektor zeigt bei allen drei Dateien auf `0x01000149`; der Reset-Stub
ruft `0x01000681` auf und verzweigt anschließend nach `0x010000C1` in die
C-Laufzeitinitialisierung. Das ist nachvollziehbarer Startcode der Anwendung,
kein identifizierter vollständiger OTA-Empfänger mit Paketfreigabe.

Die bestehenden Ghidra-Exporte enthalten je 236 Call-Referenzen; bei diesen
Referenzen wurde kein Ziel außerhalb der jeweiligen Nutzdaten gefunden.
Indirekte Aufrufe und unvollständig erschlossene Sprungtabellen begrenzen diese
Aussage ausdrücklich. Vorhandene Flash-Schreibroutinen allein sind ebenfalls
kein Nachweis für die OTA-Validierung: Sie werden unter anderem aus Codepfaden
mit Daten-/Konfigurationspuffern aufgerufen.

Lokal liegen nur die drei identifizierten 300X-FOC-Updates sowie deren Kopien
vor. Kein separat identifizierter Bootloader-Dump oder vollständiger
Controller-Flashdump wurde gefunden. In der gezielten öffentlichen Suche wurde
ebenfalls kein belegter 300X-Bootloader gefunden. Das ist kein Beweis, dass
weltweit kein solcher Dump existiert.

Öffentlich geprüfte Anknüpfungspunkte:

- [scooterhacking/niu_scooters](https://github.com/scooterhacking/niu_scooters): Dateibaum mit regionalen KQi2-/KQi3-Updates; kein dort als 300X-Bootloader ausgewiesenes Artefakt.
- [bryanjonas/ScooterHacking](https://github.com/bryanjonas/ScooterHacking): Forschung zu einem KQi1. Laut Repository liegen Firmwareartefakte außerhalb des veröffentlichten Bestands. Die Erkenntnisse zu diesem anderen Modell liefern keinen 300X-Annahmenachweis.
- [hjcday/KQi-300-X-P-Firmware](https://github.com/hjcday/KQi-300-X-P-Firmware): 300X-Updatebestand, kein dadurch belegter vollständiger Bootloader-Prüfcode.

## Welche Aussage zur Annahme möglich ist

**Bekannt:** Für gleich lange Änderungen lassen sich die bisher beobachteten
Datei-Invarianten einschließlich der Vorspann-Wortsumme herstellen. Auch die
von der Original-App berechnete Transport-CRC ist für diese Dateien reproduzierbar.

**Offen:** Ob der Fahrzeug-Empfänger weitere Vorspannfelder, Modell-/Hardware-
oder Versionsbedingungen, einen zusätzlichen Hash, einen MAC oder eine Signatur
verlangt. Diese Mechanismen sind hier mögliche offene Kategorien, keine neu
nachgewiesenen Bootloader-Prüfungen. Auch eine erfolgreiche Installation würde
nicht automatisch die korrekte Funktion einer beliebigen Codeänderung belegen.

Um diese Lücke ohne einen Updateversuch am vorhandenen Scooter zu schließen,
wäre der tatsächliche maßgebliche Prüfcode nötig, etwa aus einem bereits
vorhandenen passenden Bootloader-/Flashdump oder einer belastbaren
Herstellerimplementierung. Erst damit ließe sich ein entsprechendes Modell
erstellen und offline gegen gezielt veränderte Pakete prüfen. Ein solches
Artefakt liegt aktuell nicht vor. Deshalb lautet die Bewertung weiterhin:
**mathematisch konsistent neu kodierbar; Fahrzeugannahme unbestätigt.**

## Belege und Reproduktion auf diesem PC

- `Offline-Ergebnisse.json`: Original-APK-Hash, Quelldateihashes, CRC-Vergleiche, Änderungen und Referenzprüfung.
- `CRC-Originalmethoden.smali.txt`: die drei tatsächlich interpretierten CRC-Methoden.
- `App-Belege.txt`: relevante lokale Smali-Auszüge aus den genannten Ladepfaden.
- Reproduktionsskript im Workspace: `work/bootloader-research/offline_probe.py`.

Aus dem NIU-Workspace ausführbar mit:

```powershell
python work/bootloader-research/offline_probe.py
```

Das Skript liest ausschließlich lokale Dateien. Es importiert keine ADB-,
Bluetooth-, Netzwerk- oder seriellen Schnittstellen. Das vorhandene veröffentlichte
Firmwarepaket und das GitHub-Repository wurden durch diese Untersuchung nicht verändert.

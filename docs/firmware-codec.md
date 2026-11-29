# 300X-Firmware dekodieren und wieder kodieren

Das Paket enthält die unveränderten FOC-Originaldateien für DE, EU und US,
dekodierte Nutzdaten, die originalen Vorspänne und Endauffüllungen, lesbare
Zeichenfolgen, Thumb-Disassemblierungen und Python-Werkzeuge.

[Vollständiges ZIP herunterladen](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/raw/refs/heads/main/300X/decoded/NIU_300X_Analysepaket_2026-11-29.zip)
· [SHA-256 des ZIP](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/blob/main/300X/decoded/SHA256SUMS.txt)

**Geänderte Nutzdaten lassen sich wieder additiv kodieren und ihre beobachtete
Prüfsumme im Vorspann lässt sich neu berechnen. Die Annahme einer solchen Datei
durch den Scooter ist nicht nachgewiesen.** Es wurde kein Update gestartet und
kein Fahrzeug verändert. Die folgenden Befehle arbeiten ausschließlich mit
Dateien auf dem Computer; sie enthalten keine Bluetooth- oder Netzwerkzugriffe.

## Welche Dateien enthalten sind

| Region | Software | Hardwarekennung | Originaldatei | Dekodierte Nutzdaten |
|---|---|---|---|---:|
| DE | KBE38D05 | KBE38M02 | DE/KBE38M02.bin | 28.292 Byte |
| EU | KBE01D03 | KBE01M02 | EU/KBE01M02.bin | 28.560 Byte |
| US | KBE13D03 | KBE13M02 | US/KBE13M02.bin | 28.564 Byte |

Die DE-Datei wurde zusätzlich direkt vom NIU-Server abgerufen und stimmt mit
dem Repository-Bestand überein. EU und US stammen aus dem vorhandenen
Communityarchiv. Es handelt sich ausschließlich um Motorcontroller-/FOC-Dateien
des 300X, nicht um eine komplette Software aller Fahrzeugmodule oder um 300P-Dateien.

Je Region liegen im Paket:

- Original-BIN, unverändert und über SHA-256 identifiziert.
- `payload_decoded.analysis.dat`: dekodierte Nutzdaten, ohne Vorspann und Auffüllung.
- `header_original.dat`: die ersten 1.024 Byte der Originaldatei.
- `trailer_original.dat`: die abschließenden FF-Bytes.
- `strings.json`, `thumb_disassembly.txt` und `decode_report.json`.

Im Wurzelverzeichnis liegen `firmware_codec.py`, `test_firmware_codec.py`,
`decode_300x.py`, `Gesamtbericht.json`, `Headerbeobachtungen.json`,
`Offlinepruefung.json`, diese Anleitung und `SHA256SUMS.txt`.
Das Disassembly ist linear: Eingebettete Daten können als Befehle erscheinen.
Es ist kein wiederhergestellter Herstellerquellcode.

## Vorbereitung und Kontrolle

Das ZIP in einen neuen Ordner entpacken, dort ein Terminal öffnen. Python 3.12
oder neuer genügt; für den Codec werden keine Zusatzpakete benötigt.
Unter Windows kann je nach Installation `py` statt `python` erforderlich sein.

```sh
python test_firmware_codec.py
```

Die sieben Testmethoden prüfen alle drei Originaldateien, veränderte Nutzdaten
an jeweils drei Stellen, aktualisierte Vorspann-Prüfsummen, die unabhängige
Rückrechnung, Modulo-Überläufe, beschädigte Dateien und Bedienfehler.
Die Tests greifen auf kein Fahrzeug zu. Das Ergebnis ist eine Offline-Prüfung,
kein Annahmetest am Bootloader.

## Original dekodieren

```sh
python firmware_codec.py decode DE/KBE38M02.bin DE_neu
```

`DE_neu` darf noch nicht existieren. Das Werkzeug identifiziert das Original
über seinen vollständigen SHA-256-Wert und prüft die bekannten Vorspannfelder.
Für EU und US den entsprechenden Originalpfad verwenden.

## Unverändertes Original wiederherstellen

```sh
python firmware_codec.py encode --template DE/KBE38M02.bin --payload DE_neu/payload_decoded.analysis.dat --output DE_wiederhergestellt.bin
```

Die Vorlage liefert den vollständigen Originalvorspann und die Auffüllung.
Die Nutzdaten werden erneut kodiert, die beobachtete Vorspann-Prüfsumme wird
berechnet. Bei unveränderten Nutzdaten muss die komplette Ausgabedatei bytegenau
dem Original entsprechen. Der daneben erzeugte JSON-Bericht bestätigt
`whole_original_restored_byte_exact: true` und nennt MD5 und SHA-256.
Vorhandene Dateien werden nicht überschrieben.

## Geänderte Nutzdaten wieder kodieren

Eine separate Kopie der dekodierten Nutzdaten mit einem geeigneten Binärwerkzeug
bearbeiten. Dateilänge und Region beibehalten. Beispiel für eine bereits
bearbeitete Datei `DE_bearbeitet.dat`:

```sh
python firmware_codec.py encode --template DE/KBE38M02.bin --payload DE_bearbeitet.dat --output DE_experiment.unverified.bin --allow-modified
```

Der Codec kodiert die übergebenen Bytes und aktualisiert die 32-Bit-Wortsumme
im Vorspann. Alle anderen Vorspannbytes und die FF-Auffüllung bleiben unverändert.
Die Ausgabe muss zur Kennzeichnung auf `.unverified.bin` enden; der Bericht nennt
`payload_modified: true` und `device_acceptance_tested: false`.
Er prüft die mathematische Rückgewinnung der übergebenen Nutzdaten, nicht deren
Programmlogik, Kompatibilität oder Annahme durch das Fahrzeug.

Längenänderungen und unbekannte Originalvorlagen werden abgelehnt. Der Codec
erzeugt keine aktive `update.json` und keine Firmwareangebote. Ein geänderter
MD5-Wert in einer Update-Beschreibung würde lediglich die Dateiprüfung auf
App-Seite anpassen; er beweist keine Freigabe durch den Fahrzeug-Bootloader.

## Beobachtetes Dateiformat

Jede Originaldatei hat 29.696 Byte. Ab Dateioffset `0x400` werden ausgerichtete
32-Bit-Wörter in Little Endian kodiert:

```text
Dekodieren: P = (C - K) modulo 2^32
Kodieren:   C = (P + K) modulo 2^32
Prüfsumme:  S = Summe aller dekodierten Little-Endian-32-Bit-Wörter modulo 2^32
```

K, Nutzdatenlänge und S stehen im Vorspann als **Big-Endian-32-Bit-Werte**:

| Region | K | Offset S | S des Originals | Offset K | Offset Nutzdatenlänge |
|---|---|---|---|---|---|
| DE | 0x0002FC23 | 0x28 | 0xB0C79EEC | 0x6B | 0x8E |
| EU | 0x0007154A | 0x44 | 0xD2FB7893 | 0x6D | 0x9C |
| US | 0x000C2F3F | 0x45 | 0x4B359A86 | 0x69 | 0x7C |

Die Wortsumme stimmt in allen drei Originalen exakt überein. Die Zuordnung wird
zusätzlich durch unabhängige Nachrechnung und Änderungstests gestützt. Diese
Offsets gelten für die drei identifizierten Dateien. Eine allgemeine Regel,
wie NIU die Positionen wählt, wurde nicht bestimmt. Weitere Vorspannfelder
und mögliche zusätzliche Prüfungen bleiben unbekannt. Die additive Kodierung
und Wortsumme sind keine nachgewiesene kryptografische Herstellersignatur.

## Was noch zum Nachweis der Annahme fehlt

Die vorliegenden FOC-Updates enthalten keinen als solchen identifizierten
vollständigen OTA-Bootloader. Die bisherige Emulation untersucht Anwendungscode
und kann dessen Annahmeentscheidung nicht ersetzen. Auch die berechenbare
CRC16 des OTA-Transportwegs belegt nur eine Übertragungsprüfung, nicht die
vollständige Paketfreigabe.

Für einen belastbaren Nachweis fehlen der maßgebliche Prüfcode beziehungsweise
ein damit übereinstimmendes vollständiges Modell und schließlich ein kontrollierter
Annahmetest. Am vorhandenen Scooter wurde dies ausdrücklich nicht durchgeführt.
Das Paket beansprucht daher weder eine NIU-Signierung noch eine bestätigte
Installierbarkeit geänderter Firmware.

## Im Git-Checkout arbeiten

Die Werkzeuge liegen dort unter `analysis/scripts/`. Beispiel:

```sh
python analysis/scripts/test_firmware_codec.py
python analysis/scripts/firmware_codec.py decode 300X/DE/KBE38M02.bin analysis/generated/DE_codec
```

Zusätzliche Details: [Firmwarevergleich](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/blob/main/docs/firmware-comparison.md),
[Reproduktion](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/blob/main/docs/reproduce.md) und
[Quellen](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/blob/main/docs/provenance.md).

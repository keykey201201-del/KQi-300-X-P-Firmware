# Suche nach einem passenden NIU KQi 300X-Bootloader oder vollständigen Flashdump

Stand: 29.11.2026. Recherche und Dateianalyse ausschließlich auf dem PC.

**Es wurde kein als passend belegter 300X-Bootloader und kein vollständiger
300X-Controller-Flashdump gefunden.** Damit ist die vollständige Offline-Prüfung
der Annahme geänderter Firmware weiterhin nicht möglich. Das Ergebnis bedeutet
nicht, dass ein solcher Dump nirgends existiert: Private Gruppen, nicht indexierte
Dateien und nicht zugängliche Anhänge bleiben außerhalb des belegten Suchumfangs.

## Umfang der Suche

| Bereich | Tatsächlich geprüft |
|---|---|
| Öffentliche GitHub-Projekte | 18 Repositories, 437 Dateieinträge in den jeweiligen aktuellen Standardzweigen |
| Zweige | 19 gelistete Zweige; zusätzliche abweichende Zweigstruktur geprüft |
| Forks des Hauptarchivs | Alle sieben übrigen im API-Ergebnis gelisteten Forks; unser eigenes Analyse-Repository wurde als unabhängige Quelle ausgeschlossen |
| Releases | Release-Listen der 18 Repositories; dort keine Release-Assets gefunden |
| Git-Historie | 59 über die öffentlich angebotenen Git-Refs erreichbare Commits aus drei zentralen Archiven |
| Issues und Kommentare | 175 öffentliche Einträge aus acht gezielt abgefragten Projekten, einschließlich geschlossener Issues und Pull-Request-Einträge des Issues-Endpunkts |
| Binärabgleich | 26 gefundene Dateieinträge über Git-Blob-Identität als bytegleiche Kopien unserer bekannten 300X-OTA-Dateien erkannt |
| Neuer anders benannter BIN-Kandidat | Heruntergeladen, Git-Blob geprüft und mit einer bekannten KQi3-Pro-OTA verglichen; nicht ausgeführt |
| Weitere öffentliche Quellen | Deutsche Scooterforen, Endless Sphere, öffentlich indexierte russische/chinesische Suchtreffer, GitLab/Gitee-Suche, ScooterHacking-Dateiarchiv und Ersatzteil-/Hardwarekennungen |

Die Repository-Baumantworten waren nicht abgeschnitten. Die Historienprüfung
umfasst die aktuell über die öffentlichen Refs erreichbare Historie, nicht
gelöschte und unerreichbare Git-Objekte oder einen Nachweis vollständiger
weltweiter Archivabdeckung. Die genaue Such- und Auswahlmethodik steht in den
JSON-Dateien; keine reine Trefferzahl wurde als Kompatibilitätsnachweis gewertet.

## Wesentliche Funde und Ausschlussgründe

### Die bekannten 300X-Dateien sind weiterhin die einzigen belegten 300X-BINs

[hjcday/KQi-300-X-P-Firmware](https://github.com/hjcday/KQi-300-X-P-Firmware)
enthält DE `KBE38M02.bin`, EU `KBE01M02.bin` und US `KBE13M02.bin`.
Die Dateien haben jeweils 29.696 Byte. Die Historie des Archivs umfasst 18
Commits und enthält für die geprüften Binär-/Dump-Dateikandidaten nur diese drei
verschiedenen BIN-Blobs. In den sieben übrigen Forks liegen dieselben drei
Dateiinhalte vor. Das sind Kopien, keine zusätzlichen Firmwareversionen oder Dumps.

[jerridev/300X-US](https://github.com/jerridev/300X-US) enthält dieselben EU-
und US-Dateien. Auch dessen 16-Commit-Historie brachte keinen zusätzlichen
Bootloaderkandidaten hervor.

Die 25-Commit-Historie von
[scooterhacking/niu_scooters](https://github.com/scooterhacking/niu_scooters)
enthält neben den älteren KQi2-/KQi3-Dateien auch historische 300X-Pfade unter
`KQI300/300X/`. Auch diese drei historischen Dateien sind exakt die bereits
bekannten DE-/EU-/US-OTA-Dateien. Das ist ein relevanter historischer Fund,
aber kein neuer Bootloader oder vollständiger Dump.

Unsere frühere Analyse identifiziert in diesen Dateien den kodierten
Anwendungscode und die beobachtete Wortsumme. Kein vollständiger maßgeblicher
OTA-Bootloader wurde darin identifiziert. Der Dateiname oder die Verfügbarkeit
einer `.bin` allein belegt keinen vollständigen Controller-Flashdump.

### Anders benannte Datei: nur zwei geänderte Bytes einer KQi3-OTA

Im Projekt
[Meapsa/niu-kqi3-pro-hacking](https://github.com/Meapsa/niu-kqi3-pro-hacking)
liegt `firmware_45kph.bin`. Der Dateiname suggeriert eine Modifikation; die
README bezeichnet die Versuche selbst als nicht funktionierend. Die Datei
wurde trotzdem als möglicher anders benannter Fund untersucht.

| Eigenschaft | Ergebnis |
|---|---|
| Größe | 27.608 Byte |
| SHA-256 | `883b82f63853d793365c28f1cfb2f831fd50acdcb3c728c5fa61e1bffe0bfa95` |
| Vergleich | KQi3 Pro US `OTA_NIU_K3E13J23_32KPH_Pro_220718(1).bin` |
| Größenunterschied | 0 Byte |
| Unterschiedliche Bytepositionen | 2 |

Es wurde kein zusätzlicher Bootloaderbereich angehängt. Die Datei ist eine
minimal veränderte KQi3-Pro-OTA-Datei und hat keinen belegten 300X-Hardwarebezug.
Sie eignet sich daher nicht als gesuchter 300X-Flashdump. Die Rohdatei bleibt
lokal im Recherche-Arbeitsordner; sie wurde nicht als 300X-Datei veröffentlicht
oder an ein Fahrzeug übertragen.

### Forschungsprojekte anderer NIU-Modelle liefern keinen passenden Dump

- [BaesTheorem/niu-kqi](https://github.com/BaesTheorem/niu-kqi/tree/main/firmware)
  dokumentiert eine KQi-Air-Analyse. Die Binärdateien werden dort nicht im
  Repository mitgeführt. Das dokumentierte Beispiel betrifft zudem den
  Lichtcontroller, nicht den 300X-FOC-Bootloader.
- [bryanjonas/ScooterHacking](https://github.com/bryanjonas/ScooterHacking)
  untersucht einen KQi1. Die veröffentlichten Quellen und Release-Listen
  enthalten keinen passenden 300X-Flashdump; private, ignorierte Artefakte
  sind damit nicht öffentlich verfügbar.
- [belveder79/NIUScooterHacking](https://github.com/belveder79/NIUScooterHacking)
  beschäftigt sich mit KQi3-BMS-Kommunikation. Dateien mit `factory` im Namen
  sind ESP32-/Tasmota-Images und kein vollständiger NIU-FOC-Dump.
- [Laufbursche42/niu-unlock](https://github.com/Laufbursche42/niu-unlock)
  enthält BLE-Werkzeuge und Protokollnotizen, aber in den geprüften Bäumen und
  Releases keinen Bootloaderdump. Die getrennten SWD-Recovery-Projekte im
  Portfolio betreffen andere Herstellermodelle; die bloße Nennung von SWD
  auf derselben Übersichtsseite ist kein 300X-Fund.

### „Full STM32 firmware dump“ ist hier eine Anfrage, kein Download

Der Thread
[Full STM32 firmware dump of LBMCHK2AE controller from working NIU NQi Sport](https://endless-sphere.com/sphere/threads/full-stm32-firmware-dump-of-lbmchk2ae-controller-from-working-niu-nqi-sport.128334/)
wirkt im Suchergebnis zunächst vielversprechend. Tatsächlich sucht der Autor
selbst eine Datei für einen NQi Sport mit anderem Controller. In den sichtbaren
Antworten ist kein bereitgestellter 300X-Dump enthalten. Die dortigen Behauptungen
über Ausleseschutz wurden nicht als Feststellung zum 300X übernommen.

Ein weiterer russischer Fund im
[Super-Soco-Thread auf 4PDA](https://4pda.to/forum/index.php?showtopic=1085845&st=600)
bezieht sich auf andere Controller beziehungsweise NIU M+ Sport. Die dort
diskutierten Speicheradressen und Schutzprüfungen sind kein Nachweis für den
KBE-Controller des 300X und wurden nicht auf unseren Scooter übertragen.

### Öffentliche Archive, Foren und Hardwarekennungen

Der öffentlich erreichbare
[ScooterHacking-Firmwareindex](https://firmware.scooterhacking.org/)
listet andere Scooterfamilien. Ein dort vorhandenes `blebootloader.hex` gehört
zum Xiaomi-M365-BLE-Bereich, nicht zum 300X-Motorcontroller.

Gezielt geprüft wurden unter anderem die Threads
[NIU KQi 300 P/X Firmware](https://www.escooter-treff.de/threads/niu-kqi-300-p-x-firmware.19687/),
[dessen letzte Seite](https://www.escooter-treff.de/threads/niu-kqi-300-p-x-firmware.19687/page-3),
[Kqi300x Tuning, Seite 6](https://www.escooter-treff.de/threads/kqi300x-tuning.21160/page-6),
[Seite 13](https://www.escooter-treff.de/threads/kqi300x-tuning.21160/page-13)
und [RollerPlausch](https://rollerplausch.com/threads/niu-kqi-300x.11094/).
Die dort geprüften Fundstellen führen zu Versionsangaben, OTA-Wechseln oder
den bekannten Archiven, nicht zu einem belegten Bootloaderdump. Es wird nicht
behauptet, sämtliche Beiträge aller Foren vollständig gelesen zu haben.

Zusätzlich wurde mit den bekannten OTA-Kennungen `KBE38M02`, `KBE01M02`,
`KBE13M02`, dem bekannten Controller-Modellhinweis `ERT-F06AY083-B` und der
US-Ersatzteilnummer `H0202044` gesucht. Öffentlich gefundene
[Ersatzteilangaben](https://www.scooterworks.com/products/motor-controller-niu-kqi-300x-h0202044)
sind Hardwareangebote, keine Dump-Downloads. Eine Ersatzteilnummer ersetzt
keinen belegten MCU-/Bootloader-Revisionsnachweis.

## Anhänge und Zugriffslücken

Vier GitHub-Asset-Links aus den einschlägigen Upstream-Issues/-Kommentaren
ließen sich über den direkten HTTP-HEAD-Abruf nicht öffnen: HTTP 403. Ihr
Binärinhalt wurde deshalb nicht geprüft; der Fehler wurde ausdrücklich nicht
als Beweis für das Nichtvorhandensein eines Dumps gewertet.

Der zugängliche Textanhang `Usa.new.60kmh.txt` aus einem anderen Repository-
Pull-Request ist lediglich eine 453-Byte-Updatebeschreibung für `K2E13J23`
mit einem KQi2-Dateipfad. Er ist weder ein 300X-Flashdump noch selbst eine BIN.
Ein Name mit „60kmh“ ist kein Beleg für eine entsprechend funktionierende Firmware.

Der Kommentar-Endpunkt von `Laufbursche42/niu-unlock` lieferte HTTP 404.
Der übrige Code-/Baum-/Release-Abgleich dieses Projekts gelang. Auch diese
Zugriffslücke bleibt im Ergebnisbericht erhalten.

Die Suche erfasst öffentlich erreichbare beziehungsweise öffentlich indexierte
Quellen. Private Chats, geschlossene Telegramgruppen und nicht freigegebene
Händlerdateien wurden nicht betreten. Es wurden keine Personen angeschrieben,
keine Issues eröffnet und keine Käufe veranlasst.

## Was ein geeigneter künftiger Fund belegen müsste

1. Nachvollziehbare Herkunft von einem KQi 300X und Identifizierung des
   Motorcontrollers; ein Dashboard-, BLE- oder Akku-Dump genügt nicht.
2. Passende MCU-/Hardware-/Bootloader-Revision oder belastbarer Nachweis,
   dass derselbe Prüfcode die hier vorliegenden KBE-OTA-Pakete verarbeitet.
3. Tatsächlich enthaltenen Paketannahme-/Bootloadercode statt nur des
   OTA-Anwendungscodes. Ein vollständiger Flashdump müsste die betreffenden
   Speicherbereiche und deren Zuordnung erkennen lassen.
4. Einen reproduzierbaren Prüfpfad für mindestens eines unserer unveränderten
   Originalpakete, bevor daraus Aussagen über geänderte Pakete abgeleitet werden.

Bis ein solcher Fund vorliegt, bleiben Kodierung, beobachtete Vorspann-Wortsumme
und App-Transport-CRC offline nachvollziehbar. Eine vollständige Freigabeprüfung
des Fahrzeug-Bootloaders lässt sich daraus weiterhin nicht ableiten.

## Lokale Nachweise

- `Suchergebnis.json`: Zahlen, Zugriffsfehler, Kandidatenvergleich und Ergebnis.
- `Repositoryinventar.json`: alle geprüften Repositories, Zweige, Kandidatenpfade und Blob-Hashes.
- `Historienpruefung.json`: historische Binärblobs und Commitzahlen der drei Archive.
- `Kandidatenpruefung.json`: Zuordnung bekannter OTA-Kopien und Issues-/Kommentar-Metadaten; keine Fahrzeugzugangsdaten.
- Die Reproduktionsskripte liegen unter `work/bootloader-research/`.

**Kein Zugriff auf deinen Scooter, kein Update und keine Änderung an Firmware,
Einstellungen oder der installierten Handy-App.** Das GitHub-Repository wurde
für diese Recherche ebenfalls nicht verändert.

# NIU OTA Capture – experimentelle Forschungsvariante

Diese Variante erfasst Antworten der NIU-Updateprüfung. Die drei untersuchten
Download-/Firmwareübertragungsmethoden der Skate-OTA-Seite sind auf sofortige
Rückkehr gesetzt. Die Capture-Hilfsklassen rufen das BLE-SDK nicht direkt auf.
Die gewöhnlichen Fahrzeugbedienelemente der zugrunde liegenden NIU-App wurden
dadurch nicht global entfernt. Die dokumentierte Sperre ist keine Aussage über
sämtliche denkbaren Schreibpfade der gesamten Original-App.

[APK herunterladen](https://github.com/mojomedia1812/KQi-300-X-P-Firmware/releases/download/niu-research-2026-11-29-r1/NIU_Patch_OTA_Capture.apk)
· [Offline-Verifikation](publication-verification.json)

| Eigenschaft | Wert |
|---|---|
| Name | NIU OTA Capture |
| Paket | com.niu.lxckb9p |
| Basisversion | 5.12.2 |
| Plattform | Android 8 oder neuer, ARM64 |
| APK-Größe | 96.519.960 Byte |
| APK-SHA-256 | abe6d6918e188bb36dc9a89e543250e15761765bf5f5e689369848a41335ff83 |
| Gesperrte Skate-OTA-Methoden | w2, x2, y2 |
| Host-Prüfungen | 93 Assertions |

## Verwendung für eine einzelne Serverprüfung

1. Die Capture-APK installieren. Sie hat dieselbe Paketkennung und Signatur wie
   die bisherige Projekt-App NIU Patch und ersetzt diese als App-Aktualisierung.
   Die offizielle NIU-App `com.niu.manager` bleibt separat. Eine bestehende
   Projekt-App mit wichtigen Appdaten vorher nicht deinstallieren.
2. In der Capture-App anmelden und das eigene gebundene Fahrzeug auswählen.
3. Über Profil/Ich, Einstellungen und Über das Capture-Menü öffnen.
4. Für einen reinen Serverversuch eine dokumentierte einzelne Metadatenabfrage
   wählen. Gespeicherte Fahrzeugdaten und eigene Anmeldung sind Voraussetzung;
   Bluetooth ist für diese HTTP-Abfrage nicht erforderlich.
5. Den Aufnahmestand aktualisieren, die gespeicherte Antwort ansehen und bei
   Bedarf über „Aufnahmen als ZIP speichern“ exportieren. Zwischen manuellen
   Abfragen mindestens 15 Sekunden Abstand lassen.

Die älteren und experimentellen Profile deklarieren Software-/Hardwareversionen
nur in der HTTP-Abfrage; sie ändern diese Werte nicht am Scooter. Manche 300P-
Profile sind ausdrücklich Hypothesen. Den Belegstatus vor einer Interpretation
im [Quellenbericht](../ota/historical/NIU_300P_Originalversionen_2026-11-26/Quellen_und_Nachweisstatus.json) nachlesen.

Es ist nicht erforderlich, „Jetzt aktualisieren“ am Fahrzeug zu betätigen. Für
die dokumentierten Capture-Tests wurden keine Firmwareübertragung und kein
Fahrzeugupdate gestartet. Der Server kann heute andere Antworten liefern als in
den historischen Mitschnitten. Die Capture-App ist keine Garantie für einen
bestimmten Firmwarefund oder für die Annahme geänderter Firmware.

## Prüfung vor dieser Veröffentlichung

ZIP-Integrität, alle sieben DEX-Prüfsummen, Signatur, Ausrichtung, unveränderte
31 native Bibliotheken, Methodenverweise und die drei OTA-Sperren wurden erneut
offline geprüft. Die Hosttests umfassen 51 Capture-, 20 Hardwarecache- und
22 Metadaten-Lesefall-Assertions. Dabei wurde weder auf ein Handy noch auf einen
Scooter zugegriffen. Der neue [Prüfbericht](publication-verification.json)
und das [Toolprotokoll](offline-checks.txt) sind beigefügt.

Ein exportiertes ZIP kann persönliche Kennungen enthalten. Die hier publizierten
Beispiele wurden deshalb [anonymisiert](../PRIVACY.md).

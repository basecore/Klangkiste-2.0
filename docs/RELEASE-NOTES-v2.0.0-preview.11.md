# KlangKiste 2.0 – Vorschau 11

Debug-Vorschau auf Basis von `main`. „Vorschau 11“ bezeichnet den Testbuild. Der Quellcommit ist das Ziel des Tags `v2.0.0-preview.11`.

## Neu seit Vorschau 10

- **Bewegungssteuerung:** Kippen und Anklopfen (links, rechts, oben, unten) steuern das Spulen in 10- und 30-Sekunden-Sprüngen sowie Hörpause, Titelwechsel und Lautstärke ([#71](https://github.com/basecore/Klangkiste-2.0/pull/71)). Die Belegung ist frei wählbar, die Aufstellung (Hoch- oder Querformat) einstellbar. Ein Testmodus zeigt Sprachansagen, Sensorwerte, Schwellen und einen 8-Sekunden-Verlauf; jeder Schritt hat einen richtungsabhängigen Signalton. Die Einstellungen liegen in SharedPreferences, es gibt keine Datenbankänderung.
- **Bereich beim Ordnerimport:** Die Importvorschau bietet „Bereich zuweisen…“. Der Ordnername ist als Bereichsname vorgeschlagen, vorhandene Bereiche lassen sich wählen, und „Mit Unterordnern“ steuert nur, welche importierten Hörspiele den Bereich bekommen. Die Zuordnung ist optional; Dateiauswahl und Kapitel bleiben unverändert, vorhandene Bereiche bleiben erhalten ([#77](https://github.com/basecore/Klangkiste-2.0/pull/77)).
- **Bereichsvorschläge:** Unter Elternbereich → Inhalte hinzufügen prüft „Bereichsvorschläge prüfen“ die Bibliothek auf gemeinsame Serien- oder Titelnamen, etwa „Name – Folge 1“ oder „Name 12 – Titel“. Jeder Vorschlag lässt sich einzeln an- oder abwählen; zugeordnet wird erst nach „Übernehmen“. Vorhandene Bereiche werden nicht überschrieben oder doppelt vergeben ([#78](https://github.com/basecore/Klangkiste-2.0/pull/78)).
- **Playlists:** „Playlist löschen…“ ist eine eigene, sichtbare Aktion unter der Playlist. Nach der Bestätigung verschwindet die Playlist, die Hörspiele bleiben erhalten ([#77](https://github.com/basecore/Klangkiste-2.0/pull/77)).
- **Wiedergabe:** Das zuletzt gespielte Hörspiel wird nach einem App-Neustart wiederhergestellt ([#68](https://github.com/basecore/Klangkiste-2.0/pull/68)).
- **Design-Editor:** Das Standard-Design ist im Editor vorgewählt ([#69](https://github.com/basecore/Klangkiste-2.0/pull/69)).

## Bekannte offene Punkte

- [#76](https://github.com/basecore/Klangkiste-2.0/issues/76): Doppelte Hörbücher beim Import erkennen.
- [#74](https://github.com/basecore/Klangkiste-2.0/issues/74): Das Display soll beim Testen der Bewegungssteuerung eingeschaltet bleiben.
- [#72](https://github.com/basecore/Klangkiste-2.0/issues/72): Das Display bleibt bei eingeschalteten Kipp-Bewegungen nicht zuverlässig schwarz, wenn das Handy fast flach auf dem Display liegt.
- [#70](https://github.com/basecore/Klangkiste-2.0/issues/70): Die Symbole oben im Kinderplayer-Design liegen nicht exakt wie im echten Kinderplayer.
- [#64](https://github.com/basecore/Klangkiste-2.0/issues/64): Optionale Favoriten-Playlist mit den zehn am häufigsten gespielten Hörbüchern.
- [#51](https://github.com/basecore/Klangkiste-2.0/issues/51): Hörbuch per NFC-Tag starten oder fortsetzen, auch wenn das Handy gesperrt und das Display aus ist (als Option).

## Test und Installation

- Gerätetest Bereichsvorschläge: Drei Hörspiele mit gemeinsamem Namen, etwa „Testserie – Folge 1“, „Testserie – Folge 2“ und „Testserie 3“, sowie ein Hörspiel ohne Gemeinsamkeit speichern. Unter Elternbereich → Inhalte hinzufügen → „Bereichsvorschläge prüfen“ erscheint „Testserie (3)“ als neuer Bereich, das einzelne Hörspiel nicht. Nach „Übernehmen“ ist der Vorschlag beim erneuten Öffnen nicht mehr vorhanden.
- Gerätetest Ordnerimport: Einen Ordner mit einer Audiodatei im Hauptordner und einer mehrteiligen Folge im Unterordner importieren. Ohne „Mit Unterordnern“ bekommt nur die Datei im Hauptordner den Bereich, mit der Option beide; die Folge behält ihre Kapitel.
- Gerätetest Playlists: Eine Test-Playlist anlegen, „Playlist löschen…“ erst abbrechen und dann bestätigen. Das Hörspiel bleibt unter „Gespeicherte Inhalte“.
- Vor einem Signaturwechsel JSON exportieren und Audiodateien separat sichern. Bei abweichender Signatur nicht zur Probe deinstallieren: App-Daten und intern kopierte Medien würden gelöscht. Siehe [Datenmigration](https://github.com/basecore/Klangkiste-2.0/blob/main/docs/DATA-MIGRATION.md).

## Build-Nachweis

- Die Debug-Builds der Pull Requests #77 und #78 waren auf GitHub Actions erfolgreich. Lokal liefen `:app:testDebugUnitTest` und `:app:assembleDebug` für beide Stände erfolgreich; die neuen Tests `AreaSuggestionsTest` bestanden mit 9 von 9.
- Für den Release-Commit selbst führt die CI nur den Debug-Build aus, keine Unit-Tests. Ein lokaler Testlauf für genau diesen Commit liegt nicht vor.
- Gerätetest dieses APK-Builds: nicht bestätigt. Die Bereichsvorschläge (#78) und das Playlist-Löschen (#77) wurden auf dem Smartphone mit den Debug-APKs der jeweiligen Pull Requests geprüft.
- APK: `KlangKiste-2.0.0-preview.11-debug.apk`; die SHA-256-Prüfsumme liegt als Asset `KlangKiste-2.0.0-preview.11-debug.apk.sha256` bei.

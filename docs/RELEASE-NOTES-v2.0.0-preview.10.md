# KlangKiste 2.0 – Vorschau 10

Debug-Vorschau auf Basis von [`367c9c5`](https://github.com/basecore/Klangkiste-2.0/commit/367c9c5a3b3a35406893ac55630b858fb0330a05) aus `main`. „Vorschau 10“ bezeichnet den Testbuild; der App-Stand meldet weiterhin Version `2.0.0` (`versionCode 2`).

## Neu seit Vorschau 9

- **TAF-Import:** Lokal vorliegende TeddyCloud-TAF-Dateien lassen sich mit Kapitelmarken importieren ([#54](https://github.com/basecore/Klangkiste-2.0/pull/54)). Beim Ordnerimport bleiben mehrere TAFs getrennte Titel. Gleichnamige Cover haben Vorrang; in einem Ordner mit mehreren TAFs bleibt ein Titel ohne eigenes Bild beim Standardcover ([#63](https://github.com/basecore/Klangkiste-2.0/pull/63)). Das ist keine direkte Verbindung zu einer TeddyCloud-Instanz.
- **NFC:** Wiedergabe am gemerkten Hörfortschritt fortsetzen, optional beim Abnehmen stoppen oder einen eigenen Stopp-Tag verwenden ([#58](https://github.com/basecore/Klangkiste-2.0/pull/58)). Zuordnungen lassen sich löschen; bei bereits vergebenen Tags warnt die App ([#61](https://github.com/basecore/Klangkiste-2.0/pull/61)).
- **Wiedergabe:** Der Zeit-Sleep-Timer blendet in den letzten 20 Sekunden aus ([#55](https://github.com/basecore/Klangkiste-2.0/pull/55)). Die Lautstärkeangleichung für Hörbücher ist im Elternbereich optional ([#57](https://github.com/basecore/Klangkiste-2.0/pull/57)).
- **Kinderplayer:** Die Tasten des Standarddesigns sind bunt ([#53](https://github.com/basecore/Klangkiste-2.0/pull/53)); Stromsparen beim Umdrehen ist standardmäßig aktiv ([#61](https://github.com/basecore/Klangkiste-2.0/pull/61)).
- **Statistik:** Die Nutzungsstatistik lässt sich im Elternbereich nach Bestätigung zurücksetzen ([#56](https://github.com/basecore/Klangkiste-2.0/pull/56)).

## Test und Installation

- Für die Abnahme sind ein erfolgreicher Debug-Build und ein dokumentierter Lauf von `:app:testDebugUnitTest` für den angegebenen Quellstand nötig. Ein erfolgreicher Debug-Workflow auf `main` allein belegt nicht, dass die Unit-Tests ausgeführt wurden.
- Gerätetest: Einen Ordner mit `a.taf`, `a.jpg`, `b.taf` und `cover.jpg` importieren. Beide TAFs müssen getrennt erscheinen. `a` bekommt `a.jpg`; `b` bleibt ohne eigenes Cover. Anschließend eine vorhandene Kapitelmarke anspringen und die Wiedergabe prüfen. Für einen NFC-Regressionstest denselben Titel erneut scannen und mit aktiviertem Stopp beim Abnehmen testen.
- Vor einem Signaturwechsel JSON exportieren und Audiodateien separat sichern. Bei abweichender Signatur nicht zur Probe deinstallieren: App-Daten und intern kopierte Medien würden gelöscht. Siehe [Datenmigration](DATA-MIGRATION.md).

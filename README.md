# KlangKiste 2.0

[![APK herunterladen](https://img.shields.io/badge/APK-GitHub%20Releases-2ea44f)](https://github.com/basecore/Klangkiste-2.0/releases) [![Android Debug APK](https://github.com/basecore/Klangkiste-2.0/actions/workflows/android-debug.yml/badge.svg?branch=main)](https://github.com/basecore/Klangkiste-2.0/actions/workflows/android-debug.yml) ![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84) ![NFC optional](https://img.shields.io/badge/NFC-optional-blue) ![KI-generiert](https://img.shields.io/badge/Code-KI--generiert-purple)

**Aus einem alten Android-Smartphone wird eine Hörbox für Kinder.** Ähnlich wie bei der MuPiBox kann eine Karte oder ein NFC-Sticker ein Hörspiel starten. Das Smartphone übernimmt Anzeige, Akku, Lautsprecher und – sofern vorhanden – den NFC-Leser. Kein Raspberry Pi, kein externer NFC-Leser und kein zusätzlicher Lautsprecher nötig. Ohne NFC lässt sich die Bibliothek über den Bildschirm bedienen.

KlangKiste 2.0 ist eine native Android-Neuentwicklung auf Basis der Ideen, Gestaltung und Medien der [KlangKiste-PWA](https://github.com/basecore/klangkiste). Der Code ist KI-generiert und KI-gestützt weiterentwickelt. Die App ist weder ein PWA-Wrapper noch ein MuPiBox-Port und benötigt keine Google Play-Dienste.

## APK herunterladen

1. Öffne [GitHub Releases](https://github.com/basecore/Klangkiste-2.0/releases). Wähle die reguläre Veröffentlichung, sobald verfügbar, und lade die `.apk` unter **Assets** herunter. Ein Eintrag mit „Pre-release“ ist eine Vorschau. Die automatisch erzeugten Quellcode-Archive sind keine Installationsdateien.
2. Öffne die APK auf dem Gerät. Erlaube bei Bedarf die Installation aus dieser Quelle nur der dafür verwendeten vertrauenswürdigen App.
3. Vor dem Wechsel von einer Debug-Vorschau auf eine anders signierte APK: JSON exportieren und Audiodateien separat sichern. Bei abweichender Signatur ist kein direktes Update möglich. Eine Deinstallation löscht die App-Daten, auch intern kopierte Medien. Hinweise: [Datenmigration](docs/DATA-MIGRATION.md).

Voraussetzungen: Android 8.0 (API 26) oder neuer; Zielversion Android 15 (API 35). Die Mindestversion ist keine Garantie für jedes Gerätemodell. NFC ist optional; dafür brauchst du ein Gerät mit aktiviertem NFC und einen passenden Tag.

<!-- Diese Galerie erst aktivieren, wenn die vier echten App-Screenshots im Repository liegen.
## App-Ansichten

| Kinderplayer | Kinderbibliothek | Elternbereich | Einstellungen |
| --- | --- | --- | --- |
| <img src="docs/screenshots/kinderplayer.png" width="180" alt="Kinderplayer mit großen Wiedergabetasten"> | <img src="docs/screenshots/kinderbibliothek.png" width="180" alt="Kinderbibliothek mit Hörbuchsammlungen"> | <img src="docs/screenshots/elternbereich.png" width="180" alt="Elternbereich mit Bibliotheksverwaltung"> | <img src="docs/screenshots/einstellungen.png" width="180" alt="Einstellungen mit der Karte Zugang zum Elternbereich"> |
-->

## Funktionen

| Bereich | Funktionen |
| --- | --- |
| Kinderplayer | Große, optional bunte Bedienelemente, optionale Bibliothek und Würfel-Taste, wählbarer Hintergrund, Schlafansicht, Hintergrundwiedergabe und Wiederaufnahme des Hörfortschritts. |
| Kinderbibliothek | Sammlungskacheln mit bis zu vier verschiedenen Covern und der Anzahl der Hörspiele. Eigene Übercover bleiben erhalten. Titel ohne Bereich bleiben sichtbar; „Alle Titel einzeln“ öffnet die flache Ansicht. |
| NFC | Tags im Elternbereich einem Titel zuordnen und im Kindermodus zum Start ans Handy halten. Die Zuordnung liegt in der App; der Tag enthält nicht das Hörspiel. |
| Bibliothek | Dateien und Ordner mit Vorschau importieren, suchen, Titel nach Alter filtern und mehrere Titel auswählen. Audiodateien können verknüpft oder in den App-Speicher kopiert werden. Wiedergabelisten und CUE-Sprungmarken werden unterstützt. |
| Hörregeln | Wiedergabezeitfenster, Ruhezeiten, Tageslimits je Wochentag (0 = unbegrenzt), Anzeige der verbleibenden Hörzeit, Abblenddauer und ein globaler Altersfilter. Titel ohne Altersempfehlung bleiben erlaubt. |
| Schlaf-Timer und Display | Timer nach Zeit oder Anzahl der Hörspiele, Displayoptionen und Stromsparansicht beim Umdrehen. |
| Elternbereich | Einmaliger Hinweis zur Rückkehr aus dem Kindermodus und eine optionale vierstellige PIN mit Wartezeiten nach Fehlversuchen. Dazu Nutzungsstatistik, Lautstärkebegrenzung und Testton, Prüfung auf eine deutsche Vorlesestimme und Android-App-Pinning. |
| Daten und Inhalte | JSON-Import und -Export, Migration bestehender PWA-Backups, erneutes Verknüpfen fehlender Audiodateien, OHRKA-Onlinekatalog für Metadaten mit separater Audiozuordnung sowie optionale Online-Beispiele. |

### Zugang zum Elternbereich

Im Kindermodus **fünfmal zügig oben rechts in die Ecke tippen**. Beim ersten Wechsel über „Zum Kindermodus“ markieren ein Kreis und ein Pfeil die richtige Stelle. Unter **Elternbereich → Einstellungen → Zugang zum Elternbereich** steht die Geste dauerhaft erklärt. In der Karte lässt sich die vierstellige PIN aktivieren, ändern oder deaktivieren. Ohne PIN – der Standardeinstellung – führt die Geste direkt zurück.

Bei aktivierter PIN sperrt die App nach fünf falschen Eingaben für 30 Sekunden, nach zehn für zwei Minuten und ab der dritten Sperre jeweils für fünf Minuten. Die Restzeit steht im Dialog; Schließen und erneutes Öffnen setzt sie nicht zurück. Die Eltern-PIN schützt den App-internen Zugang, nicht das Android-Gerät selbst.

### Zufallswiedergabe im Kindermodus

Unter **Elternbereich → Einstellungen → Kindermodus & Bibliothek** lässt sich „Würfel-Taste anzeigen“ einschalten. Standardmäßig ist sie ausgeblendet. Der Zufall berücksichtigt nur sichtbare Titel mit Audio innerhalb der eingestellten Altersgrenze. Wenn Alternativen vorhanden sind, wird der aktuelle Titel nicht erneut gewählt. Ohne passenden Titel bleibt die Taste deaktiviert.

## Schnellstart

1. Im Elternbereich eigene Hörspiele oder Musik importieren.
2. Optional einen NFC-Tag scannen und einem Titel zuordnen.
3. Bibliothek, Würfel-Taste, Altersfilter und Hörregeln in den Einstellungen festlegen. Bei Bedarf die Eltern-PIN einschalten.
4. „Zum Kindermodus“ wählen, den einmaligen Hinweis lesen und einen Titel abspielen, würfeln oder einen zugeordneten Tag ans Handy halten.
5. Für die Rückkehr fünfmal oben rechts tippen und, falls aktiviert, die PIN eingeben.

Lokale Audiodateien lassen sich offline abspielen. Verknüpfte Dateien müssen für die App erreichbar bleiben. Ein JSON-Backup ersetzt keine Sicherung der Audiodateien.

## Ausblick

- Hörregeln übersichtlicher gestalten: Zeit- und Wochentagsauswahl statt Eingabeformaten und besser sichtbare Resthörzeit.
- Optionale Inhalte-Plugins prüfen, etwa für die ARD Mediathek oder für Spotify ausschließlich online. Beide sind noch nicht enthalten und hängen von Schnittstellen, Nutzungsbedingungen und gegebenenfalls einem Konto ab. Spotify-Downloads für die Offline-Bibliothek sind nicht geplant.

## Entwickeln und testen

Native App mit Kotlin, Jetpack Compose, Room und Media3. Für den lokalen Build: JDK 17, Android SDK 35 und Build-Tools 35.0.0. Der erste Lauf benötigt Internet.

```sh
bash scripts/stage-original-media.sh
bash ./gradlew :app:testDebugUnitTest :app:assembleDebug
```

[GitHub Actions](https://github.com/basecore/Klangkiste-2.0/actions/workflows/android-debug.yml) baut die Debug-APK und prüft die verpackten Originalmedien. Das Artefakt `KlangKiste-2.0-debug-apk` ist zum Testen gedacht. Siehe [Funktionsmatrix](FEATURE-MATRIX.md), [Fairphone-5-Testplan](docs/FAIRPHONE-5-TESTPLAN.md) und [Release-Notizen für 2.0.0](docs/RELEASE-NOTES-v2.0.0.md). Fehler bitte mit Modell, Android-Version, App-Version und Schritten zur Reproduktion unter [Issues](https://github.com/basecore/Klangkiste-2.0/issues) melden.

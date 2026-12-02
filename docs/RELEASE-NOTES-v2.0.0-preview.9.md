# KlangKiste 2.0 – Vorschau 9

## Neu

- Eingebettete Coverbilder in MP3-Dateien werden beim Import unterstützt. Wenn eine MP3 ein JPEG- oder PNG-Cover enthält und keine separate Coverdatei vorhanden ist, wird dieses Bild als Titelcover übernommen.
- Das eingebettete Cover erscheint im Elternbereich und im Kinderbereich.
- MP3-Dateien ohne eingebettetes Cover behalten den bisherigen Musiknoten-Fallback.

## Bereits enthalten

- Wiedergabelisten und CUE-Sprungmarken für Hörspiele.
- Eigene Coverbilder für Titel und Sammlungen.
- Kinderplayer-Design-Editor mit anpassbaren Farben, Formen, Schriftgröße, Elementpositionen und Hintergrundbildern.
- Eigene Themes beziehungsweise Designs, darunter „Prinzessin“ und „Ozean“.
- NFC-Zuordnung, Hörregeln, Schlaf-Timer, Elternbereich, Statistiken, Backup und OHRKA-Katalog.

## Tests

- Unit-Tests und Debug-Build: `./gradlew :app:testDebugUnitTest :app:assembleDebug` erfolgreich.
- GitHub Actions: [Android Debug APK für Feature-Commit 503591e](https://github.com/basecore/Klangkiste-2.0/actions/runs/46975759599) erfolgreich.
- Gerätetest: Eingebettetes MP3-Cover im Eltern- und Kinderbereich bestätigt.

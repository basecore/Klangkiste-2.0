# KlangKiste 2.0.0-preview.8 — Kinderplayer-Design-Editor

Diese Vorschau bringt einen Design-Editor für den Kinderplayer. Du siehst Änderungen sofort in einer Vorschau, die dieselbe Oberfläche nutzt wie der echte Kindermodus.

## Neu

- Vorschau im Format deines Displays unter **Elternbereich → Einstellungen → Kinderplayer-Design**.
- Tasten und Elemente in der Vorschau antippen, um Farbe und Form zu ändern.
- Schriftart, Textgröße und Standard-Tastenform einstellbar; einzelne Tasten können abweichend geformt werden.
- **Anordnen:** Elemente per Ziehen verschieben, optional mit Raster (5 %), und Anordnung zurücksetzen.
- Bibliothek und Würfel sowie Sleep-Timer, Hörzeit-Timer, Akku und WLAN bewegen sich als Gruppe.
- Eigene Vorschau für den Schlaf-Hintergrund mit Farbe oder Bild.
- Die Designs **Prinzessin** und **Ozean** bringen eigene Hintergründe mit, im Editor und im echten Kinderplayer.

## Verwendung

1. Öffne **Elternbereich → Einstellungen → Kinderplayer-Design**.
2. Wähle „Prinzessin“ oder „Ozean“, oder passe das Design selbst an.
3. Tippe Elemente in der Vorschau an oder schalte „Elemente ziehen statt antippen“ ein.
4. Tippe auf **Anwenden** und öffne den Kindermodus.

## Getestet

- Unit-Tests und Debug-Build liefen erfolgreich.
- Der Gerätetest der Vorschau und der Hintergründe im Kinderplayer wurde auf einem Gerät bestätigt.
- Nicht eigens geprüft: Neustart mit angewendeten Designs, kleine Displays und ein zweites Gerät.

## Hinweise

- Dies ist eine Debug-Vorschau zum Testen.
- Exportierte Designs können zusätzliche Felder für Schrift, Formen und Positionen enthalten. Ältere Versionen lehnen unbekannte Felder beim Import vermutlich ab.
- Die Schlaf-Ansicht nutzt bei „Prinzessin“ und „Ozean“ weiterhin den Standard-Schlafhintergrund.
- Vor einem Wechsel auf eine anders signierte APK: JSON-Backup exportieren und Audiodateien separat sichern. Bei unterschiedlicher Signatur ist kein direktes Update möglich; eine Deinstallation kann App-Daten und intern kopierte Medien löschen.

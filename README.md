# KlangKiste 2.0

[![APK herunterladen – Vorschau 11](https://img.shields.io/badge/APK-Vorschau%2011-2ea44f)](https://github.com/basecore/Klangkiste-2.0/releases/download/v2.0.0-preview.11/KlangKiste-2.0.0-preview.11-debug.apk) [![Android Debug APK](https://github.com/basecore/Klangkiste-2.0/actions/workflows/android-debug.yml/badge.svg?branch=main)](https://github.com/basecore/Klangkiste-2.0/actions/workflows/android-debug.yml) ![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-orange) ![NFC optional](https://img.shields.io/badge/NFC-optional-blue) ![KI-generiert](https://img.shields.io/badge/Code-KI--generiert-purple)

**Aus einem alten Android-Smartphone wird eine Hörbox für Kinder.** Ähnlich wie bei der MuPiBox kann eine Karte oder ein NFC-Sticker ein Hörspiel starten. Das Smartphone übernimmt Anzeige, Akku, Lautsprecher und – sofern vorhanden – den NFC-Leser. Kein Raspberry Pi, kein externer NFC-Leser und kein zusätzlicher Lautsprecher nötig. Ohne NFC lässt sich die Bibliothek über den Bildschirm bedienen.

KlangKiste 2.0 ist eine native Android-Neuentwicklung auf Basis der Ideen, Gestaltung und Medien der [KlangKiste-PWA](https://github.com/basecore/klangkiste). Der Code ist KI-generiert und KI-gestützt weiterentwickelt. Die App ist weder ein PWA-Wrapper noch ein MuPiBox-Port und benötigt keine Google Play-Dienste.

## Idee & Konzept

**Idee und Konzept:** Sebastian Rößer  
**Kontakt:** [basecore@gmx.de](mailto:basecore@gmx.de)  
**GitHub-Projekt:** [github.com/basecore/Klangkiste-2.0](https://github.com/basecore/Klangkiste-2.0)

**Entwickelt mit:** Perplexity mit @GitHub GPT-6.2 Sol  
**Lizenz:** MIT

Die App wurde als praktische, lokale Hörbox für Kinder entwickelt. Eigene Hörspiele, Musik und Sprachansagen bleiben auf dem Gerät; ein Konto, eine Cloud-Anmeldung oder Google Play-Dienste sind nicht erforderlich.

## Standardstimme

Standardmäßig verwendet KlangKiste 2.0 die Stimme **120101 – Gudrun** von [ttmaker.com](https://ttmaker.com).

Falls die Sprachausgabe später erweitert wird, kann diese Standardzuordnung angepasst werden. Eigene Sprachansagen bleiben weiterhin lokal auf dem Gerät gespeichert.

## APK herunterladen

1. Lade die [Debug-APK für Vorschau 11 direkt herunter](https://github.com/basecore/Klangkiste-2.0/releases/download/v2.0.0-preview.11/KlangKiste-2.0.0-preview.11-debug.apk). Die Datei `KlangKiste-2.0.0-preview.11-debug.apk` liegt auch unter **Assets** auf der [Release-Seite](https://github.com/basecore/Klangkiste-2.0/releases/tag/v2.0.0-preview.11); die Prüfsumme liegt als `.sha256`-Datei bei. Die automatisch erzeugten Quellcode-Archive sind keine Installationsdateien.
2. Vorschau 11 ist ein Pre-release zum Testen. Die [veröffentlichten Versionshinweise](https://github.com/basecore/Klangkiste-2.0/releases/tag/v2.0.0-preview.11) beschreiben die Bewegungssteuerung, die Bereichszuordnung beim Ordnerimport, die Bereichsvorschläge, das Löschen von Playlists sowie den Build-Nachweis. Ein Gerätetest dieses APK-Builds ist dort noch nicht bestätigt. Frühere Vorschauen findest du unter [GitHub Releases](https://github.com/basecore/Klangkiste-2.0/releases).
3. Öffne die APK auf dem Gerät. Erlaube bei Bedarf die Installation aus dieser Quelle nur der dafür verwendeten vertrauenswürdigen App.
4. Vor dem Wechsel von einer Debug-Vorschau auf eine anders signierte APK: JSON exportieren und Audiodateien separat sichern. Bei abweichender Signatur ist kein direktes Update möglich. Eine Deinstallation löscht die App-Daten, auch intern kopierte Medien. Hinweise: [Datenmigration](docs/DATA-MIGRATION.md).

Voraussetzungen: Android 8.0 (API 26) oder neuer; Zielversion Android 15 (API 35). Die Mindestversion ist keine Garantie für jedes Gerätemodell. NFC ist optional; dafür brauchst du ein Gerät mit aktiviertem NFC und einen passenden Tag.

### Neu in Vorschau 11 (seit Vorschau 10)

Diese Änderungen stecken in der APK von Vorschau 11. Details stehen in den [Versionshinweisen für Vorschau 11](docs/RELEASE-NOTES-v2.0.0-preview.11.md).

- **Bewegungssteuerung:** Spulen, Pause, Titelwechsel und Lautstärke per Kippen und Anklopfen, mit Testmodus ([#71](https://github.com/basecore/Klangkiste-2.0/pull/71)).
- **Bereich beim Ordnerimport:** Beim Import optional einen Bereich zuweisen, mit oder ohne Unterordner ([#77](https://github.com/basecore/Klangkiste-2.0/pull/77)).
- **Bereichsvorschläge:** Die Bibliothek nach gemeinsamen Serien- oder Titelnamen prüfen und Bereiche nach Bestätigung zuordnen ([#78](https://github.com/basecore/Klangkiste-2.0/pull/78)).
- **Playlist löschen:** Eine eigene, sichtbare Aktion; die Hörspiele bleiben erhalten ([#77](https://github.com/basecore/Klangkiste-2.0/pull/77)).
- **Wiedergabe:** Das zuletzt gespielte Hörspiel kehrt nach einem App-Neustart zurück ([#68](https://github.com/basecore/Klangkiste-2.0/pull/68)).
- **Design-Editor:** Das Standard-Design ist vorgewählt ([#69](https://github.com/basecore/Klangkiste-2.0/pull/69)).

<!-- Diese Galerie erst aktivieren, wenn die vier echten App-Screenshots im Repository liegen.
## App-Ansichten

| Kinderplayer | Kinderbibliothek | Elternbereich | Einstellungen |
| --- | --- | --- | --- |
| <img src="docs/screenshots/kinderplayer.png" width="180" alt="Kinderplayer mit großen Wiedergabetasten"> | <img src="docs/screenshots/kinderbibliothek.png" width="180" alt="Kinderbibliothek mit Hörbuchsammlungen"> | <img src="docs/screenshots/elternbereich.png" width="180" alt="Elternbereich mit Bibliotheksverwaltung"> | <img src="docs/screenshots/einstellungen.png" width="180" alt="Einstellungen mit der Karte Zugang zum Elternbereich"> |
-->

## Funktionen

| Bereich | Funktionen |
| --- | --- |
| Kinderplayer | Große, im Standarddesign bunte Bedienelemente, optionale Bibliothek und Würfel-Taste, wählbarer Hintergrund mit Farbpalette, Schlafansicht, Hintergrundwiedergabe und Wiederaufnahme des Hörfortschritts. Im Design-Editor lassen sich Tastenfarben und -formen, Schriftart, Textgröße und die Position der Elemente ändern. Die Designs „Prinzessin“ und „Ozean“ bringen eigene Hintergründe mit. |
| Kinderbibliothek | Sammlungskacheln mit bis zu vier verschiedenen Covern und der Anzahl der Hörspiele. Eigene Übercover bleiben erhalten. Titel ohne Bereich bleiben sichtbar; „Alle Titel einzeln“ öffnet die flache Ansicht. |
| NFC | Tags im Elternbereich einem Titel zuordnen und im Kindermodus zum Start oder Fortsetzen ans Handy halten. Optional stoppt die Wiedergabe beim Abnehmen; ein eigener Stopp-Tag ist ebenfalls möglich. Zuordnungen lassen sich löschen, und die App warnt bei schon vergebenen Tags. Die Zuordnung liegt in der App; der Tag enthält nicht das Hörspiel. |
| Bibliothek | Dateien und Ordner mit Vorschau importieren, suchen, Titel nach Alter filtern und mehrere Titel auswählen. Audiodateien können verknüpft oder in den App-Speicher kopiert werden. Beim Ordnerimport lässt sich optional ein Bereich zuweisen. Wiedergabelisten, CUE-Sprungmarken und lokale TeddyCloud-TAF-Dateien mit Kapitelmarken werden unterstützt. Gleichnamige Bilddateien haben beim Cover-Import Vorrang. Bei mehreren TAFs im selben Ordner erhalten TAFs ohne eigenes Bild kein anderes Ordnercover. Eingebettete JPEG- und PNG-Cover aus MP3-Dateien werden genutzt, sofern kein vorrangiges Cover vorliegt. |
| Playlists | Mehrere Hörspiele in fester Reihenfolge abspielen: Playlists erstellen und umbenennen, Titel hinzufügen, verschieben und entfernen, eine Startposition je Titel festlegen, einem NFC-Tag zuordnen und über „Playlist löschen…“ entfernen. Beim Löschen bleiben die Hörspiele erhalten. |
| Bereiche | Hörspiele lassen sich Bereichen zuordnen, die im Kindermodus als Sammlungskacheln erscheinen: manuell für mehrere markierte Titel, beim Ordnerimport (optional mit Unterordnern) und über „Bereichsvorschläge prüfen“ für Titel mit gemeinsamem Serien- oder Titelnamen. Nichts wird ohne Bestätigung zugeordnet; vorhandene Bereiche bleiben erhalten. |
| Bewegungssteuerung | Kippen und Anklopfen (links, rechts, oben, unten) steuern Spulen in 10- und 30-Sekunden-Sprüngen, Hörpause, Titelwechsel und Lautstärke. Die Belegung ist frei wählbar, die Aufstellung (Hoch- oder Querformat) einstellbar. Ein Testmodus zeigt Sprachansagen, Sensorwerte, Schwellen und einen 8-Sekunden-Verlauf; jeder Schritt hat einen richtungsabhängigen Signalton. |
| Hörregeln | Eigene Einstellungskarte für Wiedergabefenster, Ruhezeiten und Tageslimits je Wochentag. Resthörzeit und Sperrhinweise im Kindermodus, Abblenddauer und globaler Altersfilter. Titel ohne Altersempfehlung bleiben erlaubt. Eigene Sprachansagen für Ruhezeit, aufgebrauchtes Hörzeitlimit und Gute Nacht lassen sich im Elternbereich aufnehmen, anhören, ersetzen und zurücksetzen. Die Ansage zur maximalen Lautstärke bleibt unverändert. |
| Schlaf-Timer und Display | Timer nach Zeit oder Anzahl der Hörspiele; der Zeit-Timer blendet die Wiedergabe in den letzten 20 Sekunden aus. Displayoptionen und standardmäßig aktive Stromsparansicht beim Umdrehen. |
| Elternbereich | Einmaliger Hinweis zur Rückkehr aus dem Kindermodus und eine optionale vierstellige PIN mit Wartezeiten nach Fehlversuchen. Dazu zurücksetzbare Nutzungsstatistik, optionale Lautstärkeangleichung für Hörbücher, Lautstärkebegrenzung und Testton, Prüfung auf eine deutsche Vorlesestimme und Android-App-Pinning. |
| Daten und Inhalte | JSON-Import und -Export, Migration bestehender PWA-Backups, erneutes Verknüpfen fehlender Audiodateien, OHRKA-Onlinekatalog für Metadaten mit separater Audiozuordnung sowie optionale Online-Beispiele. |

### Zugang zum Elternbereich

Im Kindermodus **fünfmal zügig oben rechts in die Ecke tippen**. Beim ersten Wechsel über „Zum Kindermodus“ markieren ein Kreis und ein Pfeil die richtige Stelle. Unter **Elternbereich → Einstellungen → Zugang zum Elternbereich** steht die Geste dauerhaft erklärt. In der Karte lässt sich die vierstellige PIN aktivieren, ändern oder deaktivieren. Ohne PIN – der Standardeinstellung – führt die Geste direkt zurück.

Bei aktivierter PIN sperrt die App nach fünf falschen Eingaben für 30 Sekunden, nach zehn für zwei Minuten und ab der dritten Sperre jeweils für fünf Minuten. Die Restzeit steht im Dialog; Schließen und erneutes Öffnen setzt sie nicht zurück. Die Eltern-PIN schützt den App-internen Zugang, nicht das Android-Gerät selbst.

### Zufallswiedergabe im Kindermodus

Unter **Elternbereich → Einstellungen → Kindermodus & Bibliothek** lässt sich „Würfel-Taste anzeigen“ einschalten. Standardmäßig ist sie ausgeblendet. Der Zufall berücksichtigt nur sichtbare Titel mit Audio innerhalb der eingestellten Altersgrenze. Wenn Alternativen vorhanden sind, wird der aktuelle Titel nicht erneut gewählt. Ohne passenden Titel bleibt die Taste deaktiviert.

### Hörregeln einrichten

1. Öffne **Elternbereich → Einstellungen → Hörregeln**. Die Karte ist immer sichtbar.
2. Nutze „Wiedergabezeit begrenzen“, wenn täglich nur ein bestimmtes Hörfenster gelten soll, etwa 07:00–19:30 Uhr. Ruhezeiten sperren dagegen bestimmte Zeiträume an ausgewählten Starttagen, auch über Mitternacht. Für eine einfache tägliche Nachtsperre genügt eine der beiden Einstellungen.
3. Lege unter „Hörzeitlimits“ fest, wie viele Minuten pro Tag an den ausgewählten Wochentagen gehört werden dürfen. Pro Wochentag gilt höchst ein Tageslimit. Ohne Eintrag ist der Tag zeitlich unbegrenzt, sofern keine andere Hörregel greift.
4. Ruhezeiten und Hörzeitlimits lassen sich über eigene Dialoge hinzufügen, bearbeiten und löschen. Wähle anschließend „Regeln speichern“.
5. Im Kindermodus zeigt die Resthörzeit oben rechts das verbleibende Tagesbudget, getrennt vom Schlaf-Timer. Ein Text am Play-Knopf erklärt eine aktive Ruhezeit, ein aufgebrauchtes Limit oder ein geschlossenes Hörfenster. Eigene Sprachansagen für Ruhezeit, aufgebrauchtes Hörzeitlimit und Gute Nacht können unter **Elternbereich → Einstellungen → Sprachansagen** aufgenommen werden.

## Schnellstart

1. Im Elternbereich eigene Hörspiele oder Musik importieren.
2. Optional einen NFC-Tag scannen und einem Titel zuordnen.
3. Bibliothek, Würfel-Taste, Altersfilter, Hörregeln und bei Bedarf eigene Sprachansagen in den Einstellungen festlegen. Optional die Eltern-PIN einschalten.
4. „Zum Kindermodus“ wählen, den einmaligen Hinweis lesen und einen Titel abspielen, würfeln oder einen zugeordneten Tag ans Handy halten.
5. Für die Rückkehr fünfmal oben rechts tippen und, falls aktiviert, die PIN eingeben.

Lokale Audiodateien lassen sich offline abspielen. Verknüpfte Dateien müssen für die App erreichbar bleiben. Ein JSON-Backup ersetzt keine Sicherung der Audiodateien.

## Offene Aufgaben (GitHub-Issues)

Diese Punkte sind als [Issues](https://github.com/basecore/Klangkiste-2.0/issues) erfasst und noch nicht umgesetzt (Stand 17. Dezember 2026):

| Issue | Thema |
| --- | --- |
| [#76](https://github.com/basecore/Klangkiste-2.0/issues/76) | Doppelte Hörbücher beim Import erkennen und nicht erneut importieren |
| [#74](https://github.com/basecore/Klangkiste-2.0/issues/74) | Das Display soll beim Testen der Bewegungssteuerung eingeschaltet bleiben |
| [#72](https://github.com/basecore/Klangkiste-2.0/issues/72) | Das Display bleibt bei eingeschalteten Kipp-Bewegungen nicht zuverlässig schwarz, wenn das Handy fast flach auf dem Display liegt |
| [#70](https://github.com/basecore/Klangkiste-2.0/issues/70) | Die Symbole oben im Kinderplayer-Design liegen nicht exakt wie im echten Kinderplayer |
| [#64](https://github.com/basecore/Klangkiste-2.0/issues/64) | Optionale Favoriten-Playlist mit den zehn am häufigsten gespielten Hörbüchern, ein- und ausschaltbar |
| [#51](https://github.com/basecore/Klangkiste-2.0/issues/51) | Hörbuch per NFC-Tag starten oder fortsetzen, auch bei gesperrtem Handy und ausgeschaltetem Display (als Option) |

## Roadmap: Umgesetzt und geplant

### Umgesetzt: Eigene Hörregeln-Karte

Die dauerhaft sichtbare Karte, die Regeleditoren, die Resthörzeit und die Sperrhinweise sind mit [PR #10](https://github.com/basecore/Klangkiste-2.0/pull/10) in `main` übernommen. Der [Debug-Build des Feature-Commits](https://github.com/basecore/Klangkiste-2.0/actions/runs/46304706958) war erfolgreich; der Gerätetest wurde bestätigt. Gradle-Unit-Tests und eigene MP3-Aufnahmen wurden nicht geprüft. Siehe [Entwurf der Versionshinweise für Vorschau 4](docs/RELEASE-NOTES-v2.0.0-preview.4.md).

### Umgesetzt: Eigene Sprachansagen

Im Elternbereich lassen sich eigene Ansagen für Ruhezeit, aufgebrauchtes Hörzeitlimit und Gute Nacht aufnehmen, anhören, ersetzen und auf die Standardtexte zurücksetzen. Die Ansage zur maximalen Lautstärke bleibt unverändert. Die Aufnahmen bleiben lokal auf dem Gerät, werden in der JSON-Sicherung berücksichtigt und funktionieren auch ohne MP3-Dateien. Die Funktion ist mit [PR #17](https://github.com/basecore/Klangkiste-2.0/pull/17) in `main` übernommen.

### Umgesetzt: Anklickbare Farbpalette

Die Hintergrundfarbe lässt sich über Farbfelder mit sichtbarer Auswahl und Vorschau wählen. Ein optionales Feld akzeptiert exakte Hexwerte; ungültige Eingaben überschreiben die gespeicherte Farbe nicht. Eigene Hintergrundbilder und der Originalhintergrund bleiben erhalten. Die Funktion ist für **v2.0.0-preview.5** vorgesehen.

### Umgesetzt: Speicher- und NFC-Anzeigen

Im Elternbereich zeigt die Speicherübersicht jetzt den internen Speicher und – falls vorhanden – die SD-Karte getrennt. Jeder Ring zeigt Belegung, freien Platz, die Belegung durch Hörspiele und Lieder sowie verknüpfte externe Dateien. NFC-zugeordnete Titel sind mit einem Badge gekennzeichnet. Die Funktion ist mit [PR #15](https://github.com/basecore/Klangkiste-2.0/pull/15) in `main` übernommen.

### Umgesetzt: Fehler im Kindermodus

Fehler im Kindermodus werden sofort angesagt und im Elternbereich sichtbar gemacht. Eine Ansage wird nicht unnötig wiederholt. Die Funktion ist mit [PR #19](https://github.com/basecore/Klangkiste-2.0/pull/19) in `main` übernommen.

### Umgesetzt: Eingebettete MP3-Cover

Beim Import wird nun auch ein in einer MP3-Datei eingebettetes Coverbild (`APIC`) verwendet, wenn keine separate Coverdatei oder Remote-URL vorhanden ist. JPEG- und PNG-Bilder werden erkannt, lokal verwaltet gespeichert und im Eltern- sowie Kinderbereich angezeigt. Die Funktion ist mit [PR #43](https://github.com/basecore/Klangkiste-2.0/pull/43) in `main` übernommen. Der [Debug-Build des Feature-Commits](https://github.com/basecore/Klangkiste-2.0/actions/runs/46975759599) war erfolgreich; der Gerätetest wurde bestätigt.

### Umgesetzt: Kinderplayer-Design-Editor

Der Editor unter **Elternbereich → Einstellungen → Kinderplayer-Design** zeigt eine Vorschau im Format des eigenen Displays, die dieselbe Oberfläche nutzt wie der echte Kindermodus. Tasten und Elemente werden in der Vorschau angetippt, um Farbe und Form zu ändern. Im Modus „Elemente ziehen statt antippen“ lassen sich Elemente verschieben, optional mit 5-%-Raster. Bibliothek und Würfel sowie Sleep-Timer, Hörzeit-Timer, Akku und WLAN bewegen sich als Gruppe. Dazu kommen eine eigene Schlaf-Vorschau und eigene Hintergründe für die Designs Prinzessin und Ozean. Die Funktion ist mit [PR #33](https://github.com/basecore/Klangkiste-2.0/pull/33) in `main` übernommen und für **v2.0.0-preview.8** vorgesehen.

### Umgesetzt: Lokaler TAF-Import

Lokal vorliegende TeddyCloud-TAF-Dateien lassen sich mit Kapitelmarken importieren ([PR #54](https://github.com/basecore/Klangkiste-2.0/pull/54)). Beim Ordnerimport sind mehrere TAFs getrennte Titel: Zu `geschichte.taf` passt zum Beispiel `geschichte.jpg`; eine andere TAF ohne eigenes Cover übernimmt dieses Bild nicht ([PR #63](https://github.com/basecore/Klangkiste-2.0/pull/63)). Der lokale Import ist keine direkte TeddyCloud-Verbindung.

### Umgesetzt: Bewegungssteuerung

Kippen und Anklopfen steuern Spulen, Hörpause, Titelwechsel und Lautstärke; ein Testmodus zeigt Sensorwerte, Schwellen und einen 8-Sekunden-Verlauf. Die Einstellungen liegen in SharedPreferences, es gibt keine Datenbankänderung. Die Funktion ist mit [PR #71](https://github.com/basecore/Klangkiste-2.0/pull/71) in `main` übernommen und in **v2.0.0-preview.11** enthalten.

### Umgesetzt: Bereiche und Playlists

Beim Ordnerimport lässt sich optional ein Bereich zuweisen ([PR #77](https://github.com/basecore/Klangkiste-2.0/pull/77)); „Bereichsvorschläge prüfen“ schlägt Bereiche für Titel mit gemeinsamem Serien- oder Titelnamen vor ([PR #78](https://github.com/basecore/Klangkiste-2.0/pull/78)). „Playlist löschen…“ ist eine eigene, sichtbare Aktion. Beides ist in **v2.0.0-preview.11** enthalten.

Die folgenden Ideen sind noch nicht umgesetzt. Reihenfolge und Machbarkeit sind offen; externe Integrationen hängen von kompatibler Hardware, verfügbaren Schnittstellen und den jeweiligen Nutzungsbedingungen ab.

### Wiedergabe, NFC und Erweiterungen

- **Bereichsvorschläge aus MP3-Tags:** Album und Interpret aus den Audiodateien lesen und daraus zusätzliche Bereichsvorschläge ableiten. Bisher nutzen die Vorschläge nur Titelnamen.
- **TeddyCloud-Anbindung als Toniebox-Alternative:** KlangKiste mit einer eigenen TeddyCloud-Instanz verbinden und Figuren-Zuordnungen synchronisieren. Wunschablauf: Eine kompatible, entsperrte Toniefigur an die NFC-Stelle des Smartphones halten oder dort aufsetzen. KlangKiste erkennt die Figur und spielt automatisch den in TeddyCloud zugeordneten Inhalt ab. Welche Figuren und Smartphones funktionieren und ob eine direkte Anbindung an die offizielle Toniecloud möglich ist, muss separat geprüft werden.
- **Offene Plugin-Schnittstelle:** Eine dokumentierte API, damit die Community Erweiterungen unabhängig von KlangKiste entwickeln und bereitstellen kann. Denkbare Beispiele sind NAS-Bibliotheken im Heimnetz, Spotify, YouTube und Mediatheken wie die ARD Mediathek. Bei Streamingdiensten nur erlaubte Wiedergabewege vorsehen; Spotify-Downloads für die Offline-Bibliothek sind nicht geplant.

### Oberfläche und Personalisierung

- **Community-Designs:** Designs lassen sich bereits als JSON importieren und exportieren. Offen ist eine Sammlung für Community-Themes, die sich separat erstellen und teilen lassen; geschützte Bilder nur bei geklärten Bildrechten.
- **Optionale CoverFlow-Ansicht:** Wie beim früheren iPod horizontal durch große Hörspielcover blättern, zusätzlich zur bestehenden Bibliotheksansicht.

### Fernverwaltung

- **Elternzugang vom eigenen Smartphone:** Das Elternhandy mit der KlangKiste koppeln, um Statistik und Einstellungen anzusehen und Änderungen vorzunehmen, ohne das Kindergerät in die Hand nehmen zu müssen. Ein Zugriff im Heimnetz mit ausdrücklicher Kopplung wäre ein möglicher erster Schritt.

## Entwickeln und testen

Native App mit Kotlin, Jetpack Compose, Room und Media3. Für den lokalen Build: JDK 17, Android SDK 35 und Build-Tools 35.0.0. Der erste Lauf benötigt Internet.

```sh
bash scripts/stage-original-media.sh
bash ./gradlew :app:testDebugUnitTest :app:assembleDebug
```

[GitHub Actions](https://github.com/basecore/Klangkiste-2.0/actions/workflows/android-debug.yml) baut die Debug-APK und prüft die verpackten Originalmedien. Das Artefakt `KlangKiste-2.0-debug-apk` ist zum Testen gedacht. Siehe [Funktionsmatrix](FEATURE-MATRIX.md), [Fairphone-5-Testplan](docs/FAIRPHONE-5-TESTPLAN.md) und [Release-Notizen für 2.0.0](docs/RELEASE-NOTES-v2.0.0.md). Fehler bitte mit Modell, Android-Version, App-Version und Schritten zur Reproduktion unter [Issues](https://github.com/basecore/Klangkiste-2.0/issues) melden.

## Lizenz

Dieses Projekt steht unter der [MIT-Lizenz](LICENSE).

Die MIT-Lizenz gilt für den Quellcode von KlangKiste 2.0. Sie gilt nicht automatisch für importierte Hörspiele, Musik, Cover, Bilder oder andere fremde Inhalte. Für diese Inhalte gelten die jeweiligen Nutzungsrechte und Lizenzen.

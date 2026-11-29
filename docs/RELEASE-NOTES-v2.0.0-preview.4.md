# KlangKiste 2.0 – APK-Vorschau 4: Hörregeln

Entwurf für `v2.0.0-preview.4`. Dieses Dokument veröffentlicht weder ein GitHub-Release noch einen Tag.

## Neu seit Vorschau 3

- Die Karte „Hörregeln“ ist im Elternbereich dauerhaft sichtbar. Ruhezeiten und Tageslimits lassen sich in eigenen Dialogen für ausgewählte Wochentage anlegen, bearbeiten und löschen.
- Im Kindermodus zeigt die Resthörzeit oben rechts das Tagesbudget getrennt vom Schlaf-Timer an. Ein Hinweis am Play-Knopf erklärt, warum gerade keine Wiedergabe möglich ist.
- Zwei optionale MP3-Ansagen sind vorbereitet. Eigene Aufnahmen sind noch nicht enthalten; die Textmeldungen benötigen keine MP3-Dateien.
- Das erlaubte Hörfenster und das bestehende Speicherformat bleiben erhalten.

## Prüfstand

[PR #10](https://github.com/basecore/Klangkiste-2.0/pull/10) ist in `main` übernommen. Der [Debug-Build](https://github.com/basecore/Klangkiste-2.0/actions/runs/46304706958) für den Feature-Stand war erfolgreich, der Gerätetest wurde bestätigt. Gradle-Unit-Tests und eigene MP3-Ansagen sind ungeprüft. Eine APK für die Veröffentlichung dieser Vorschau ist noch nicht verifiziert.

## Vor der Veröffentlichung

1. Den vorgesehenen `main`-Commit festhalten und den erfolgreichen Debug-APK-Lauf diesem Commit zuordnen. Die APK aus `KlangKiste-2.0-debug-apk` entpacken; nicht das Artefakt-ZIP oder ein Quellcode-Archiv als Installationsdatei anbieten.
2. Diese APK als Update über der zuletzt veröffentlichten Vorschau prüfen. Bei Signaturkonflikt nicht deinstallieren, bevor JSON und Audiodateien gesichert sind. Datenerhalt nur als geprüft angeben, wenn das Update verifiziert ist.
3. Vorhandene Hörregeln, beide Timer-Anzeigen und die Sperrtexte ohne MP3 auf dem Gerät kontrollieren. Wenn Ruhezeit und aufgebrauchtes Tageslimit zusammentreffen, muss beim Ende der Ruhezeit die Wiedergabe weiterhin gesperrt bleiben.
4. Erst danach den freien Tag `v2.0.0-preview.4` für genau diesen Commit auswählen, die geprüfte `.apk` anhängen und auf GitHub als Pre-release statt als reguläre Veröffentlichung kennzeichnen.

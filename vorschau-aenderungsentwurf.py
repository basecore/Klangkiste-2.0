#!/usr/bin/env python3
"""Prüft die Konsistenz des Kinderplayer-Design-Editors.

Das Skript ist ein statischer Konsistenztest für die geplanten Kotlin-Dateien.
Es ersetzt keine Gradle-Unit-Tests oder den APK-Build.
"""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent
APP = ROOT / "app" / "src" / "main" / "java" / "de" / "basecore" / "klangkiste2"
TEST = ROOT / "app" / "src" / "test" / "java" / "de" / "basecore" / "klangkiste2"

REQUIRED_FILES = [
    APP / "ui" / "KidPlayerSurface.kt",
    APP / "ui" / "KidThemeEditor.kt",
    APP / "ui" / "PlayerScreen.kt",
    TEST / "core" / "ThemeCodecTest.kt",
    TEST / "core" / "KidPlayerStyleTest.kt",
    TEST / "ui" / "KidThemeEditorTest.kt",
]

REQUIRED_SYMBOLS = {
    "KidPlayerSurface.kt": ["NAVIGATION", "STATUS", "KidEditorHooks", "KidPreviewState"],
    "KidThemeEditor.kt": ["Vorschau Kinderplayer", "Vorschau Schlaf", "Modus: Anordnen", "Modus: Bearbeiten", "Bibliothek und Würfel", "Sleep-Timer, Hörzeit-Timer, Akku und WLAN"],
    "PlayerScreen.kt": ["NAVIGATION", "STATUS", "onOpenDesignEditor", "onApplyTheme", "KidThemeBackground"],
    "ThemeCodecTest.kt": ["NAVIGATION", "STATUS", "ThemeCodec.parse", "ThemeCodec.serialize"],
    "KidPlayerStyleTest.kt": ["NAVIGATION", "STATUS", "KidPlayerPosition.fromOffsetPx", "buttonShapes"],
    "KidThemeEditorTest.kt": ["KidPreviewState", "KidEditorHooks", "themeIconColor"],
}

FORBIDDEN = {
    "KidThemeEditor.kt": ["Tastenfarben"],
}

PLACEHOLDER_PATTERNS = [
    re.compile(r"TODO\b", re.IGNORECASE),
    re.compile(r"FIXME\b", re.IGNORECASE),
    re.compile(r"<PLACEHOLDER>", re.IGNORECASE),
    re.compile(r"PLACEHOLDER", re.IGNORECASE),
]


def fail(message: str) -> None:
    print(f"FEHLER: {message}")
    sys.exit(1)


def main() -> None:
    for path in REQUIRED_FILES:
        if not path.is_file():
            fail(f"Fehlende Datei: {path.relative_to(ROOT)}")
        text = path.read_text(encoding="utf-8")
        name = path.name
        for symbol in REQUIRED_SYMBOLS.get(name, []):
            if symbol not in text:
                fail(f"{name}: erforderliches Symbol fehlt: {symbol}")
        for pattern in FORBIDDEN.get(name, []):
            if pattern in text:
                fail(f"{name}: unerlaubter Bereich vorhanden: {pattern}")
        for pattern in PLACEHOLDER_PATTERNS:
            if pattern.search(text):
                fail(f"{name}: Platzhalter gefunden: {pattern.pattern}")

    surface = (APP / "ui" / "KidPlayerSurface.kt").read_text(encoding="utf-8")
    editor = (APP / "ui" / "KidThemeEditor.kt").read_text(encoding="utf-8")
    player = (APP / "ui" / "PlayerScreen.kt").read_text(encoding="utf-8")

    if "KidPlayerItem.NAVIGATION" not in surface or "KidPlayerItem.STATUS" not in surface:
        fail("KidPlayerSurface.kt: Gruppen NAVIGATION und STATUS fehlen.")
    if "KidEditorHooks" not in editor or "KidEditorHooks" not in surface:
        fail("Editor-Hooks sind nicht konsistent verbunden.")
    if "onOpenDesignEditor" not in player or "onApplyTheme" not in player:
        fail("PlayerScreen.kt: Editor-Anbindung fehlt.")
    if "aspectRatio(9f / 16f)" not in editor:
        fail("KidThemeEditor.kt: 9:16-Vorschau fehlt.")
    if editor.count("aspectRatio(9f / 16f)") < 2:
        fail("KidThemeEditor.kt: Es werden zwei 9:16-Vorschauen erwartet.")

    print("OK: Alle erforderlichen Dateien, Symbole und Konsistenzregeln sind vorhanden.")


if __name__ == "__main__":
    main()

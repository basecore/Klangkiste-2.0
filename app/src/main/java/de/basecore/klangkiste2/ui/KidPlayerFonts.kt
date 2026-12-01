package de.basecore.klangkiste2.ui

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import de.basecore.klangkiste2.core.KidPlayerFont

/** Lädt die lokal gebündelte Schrift; fehlt die Datei, wird null (Systemschrift) geliefert. */
internal fun kidFontFamily(context: Context, font: KidPlayerFont): FontFamily? {
    val file = when (font) {
        KidPlayerFont.SYSTEM -> return null
        KidPlayerFont.COMIC_NEUE -> "ComicNeue-Regular.ttf"
        KidPlayerFont.NUNITO -> "Nunito.ttf"
        KidPlayerFont.ATKINSON -> "AtkinsonHyperlegible-Regular.ttf"
    }
    return runCatching { FontFamily(Typeface.createFromAsset(context.assets, "fonts/$file")) }.getOrNull()
}

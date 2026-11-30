package de.basecore.klangkiste2.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundColorPaletteTest {
    @Test fun acceptsSixDigitValuesAndNormalizesInput() {
        assertEquals("#1A7F6E", normalizeBackgroundHex(" #1a7f6e "))
        assertEquals("#000000", normalizeBackgroundHex("000000"))
    }

    @Test fun acceptsEightDigitsWithoutReorderingAlpha() {
        assertEquals("#801A7F6E", normalizeBackgroundHex("801a7f6e"))
        assertEquals("#00FFFFFF", normalizeBackgroundHex("#00FFFFFF"))
    }

    @Test fun rejectsInvalidInput() {
        for (input in listOf("", "#", "#ABC", "#12345", "#1234567", "#123456789", "#12G45Z", "##112233", "#12 3456", "red")) {
            assertNull(input, normalizeBackgroundHex(input))
        }
    }
}

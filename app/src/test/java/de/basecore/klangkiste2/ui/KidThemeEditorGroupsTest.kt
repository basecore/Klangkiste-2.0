package de.basecore.klangkiste2.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KidThemeEditorGroupsTest {
    @Test
    fun `editor groups cover every theme button exactly once`() {
        val expected = listOf(
            "play",
            "pause",
            "volumeUp",
            "volumeDown",
            "previous",
            "rewind",
            "forward",
            "next"
        )

        val actual = KidThemeEditorGroup.entries
        .filter { it != KidThemeEditorGroup.BACKGROUND }
        .filter { it != KidThemeEditorGroup.SLEEP_BACKGROUND }
        .flatMap { it.keys }

        assertEquals(expected, actual)
        assertEquals(expected.size, actual.toSet().size)
    }

    @Test
    fun `editor does not use a generic button color group`() {
        assertTrue(
            KidThemeEditorGroup.entries.none {
                it.title.equals("Tastenfarben", ignoreCase = true)
            }
        )
    }

    @Test
    fun `theme button color mapping covers all theme colors`() {
        val theme = de.basecore.klangkiste2.core.ThemeCodec
        .parse(de.basecore.klangkiste2.core.ThemeCodec.OCEAN_JSON)
        .getOrThrow()

        val colors = buttonKeys.map { themeButtonColor(theme, it) }

        assertEquals(
            listOf(
                theme.play,
                theme.pause,
                theme.volumeUp,
                theme.volumeDown,
                theme.previous,
                theme.rewind,
                theme.forward,
                theme.next
            ),
            colors
        )
    }
}

package de.basecore.klangkiste2

import de.basecore.klangkiste2.core.CustomVoicePrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomVoicePromptTest {

    @Test
    fun `custom prompts use private m4a files`() {
        CustomVoicePrompt.entries.forEach { prompt ->
            assertTrue(prompt.fileName.endsWith(".m4a"))
            assertFalse(prompt.fileName.endsWith(".mp3"))
        }
    }

    @Test
    fun `goodnight has a bundled fallback`() {
        assertTrue(CustomVoicePrompt.GOODNIGHT.hasBundledFallback)
    }

    @Test
    fun `quiet time and listening time have no bundled fallback yet`() {
        assertFalse(CustomVoicePrompt.QUIET_TIME.hasBundledFallback)
        assertFalse(CustomVoicePrompt.LISTENING_TIME_USED_UP.hasBundledFallback)
    }

    @Test
    fun `volume test tone is not customizable`() {
        assertTrue(
            CustomVoicePrompt.entries.none { prompt ->
                prompt.fileName == "limit.m4a" || prompt.fileName == "limit.mp3"
            }
        )
    }

    @Test
    fun `prompt ids are unique and resolvable`() {
        val ids = CustomVoicePrompt.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        CustomVoicePrompt.entries.forEach { prompt ->
            assertEquals(prompt, CustomVoicePrompt.byId(prompt.id))
        }
    }
}

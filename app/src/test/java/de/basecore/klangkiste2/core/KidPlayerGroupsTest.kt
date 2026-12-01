package de.basecore.klangkiste2.core

import de.basecore.klangkiste2.ui.KidActionGroup
import de.basecore.klangkiste2.ui.KidStatusGroup
import de.basecore.klangkiste2.ui.kidGroupOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KidPlayerGroupsTest {
    @Test
    fun `library and random belong to the same action group`() {
        assertEquals(KidActionGroup, kidGroupOf(KidPlayerItem.LIBRARY))
        assertEquals(KidActionGroup, kidGroupOf(KidPlayerItem.RANDOM))
    }

    @Test
    fun `timers battery and wifi belong to the same status group`() {
        assertEquals(KidStatusGroup, kidGroupOf(KidPlayerItem.SLEEP_TIMER))
        assertEquals(KidStatusGroup, kidGroupOf(KidPlayerItem.LISTENING_TIMER))
        assertEquals(KidStatusGroup, kidGroupOf(KidPlayerItem.BATTERY))
        assertEquals(KidStatusGroup, kidGroupOf(KidPlayerItem.WIFI))
    }

    @Test
    fun `playback controls are not grouped`() {
        assertNull(kidGroupOf(KidPlayerItem.PLAYBACK))
        assertNull(kidGroupOf(KidPlayerItem.VOLUME_DOWN))
        assertNull(kidGroupOf(KidPlayerItem.PREVIOUS))
    }

    @Test
    fun `default positions keep action and status groups on separate rows`() {
        val actionRow = DefaultKidPositions.getValue(KidPlayerItem.LIBRARY).y
        val statusRow = DefaultKidPositions.getValue(KidPlayerItem.SLEEP_TIMER).y

        assertEquals(0, actionRow)
        assertEquals(103, statusRow)

        KidStatusGroup.forEach { item ->
            assertEquals(statusRow, DefaultKidPositions.getValue(item).y)
        }
    }
}

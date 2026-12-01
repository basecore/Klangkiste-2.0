package de.basecore.klangkiste2.ui

import androidx.compose.ui.graphics.Color
import de.basecore.klangkiste2.core.KidPlayerItem
import de.basecore.klangkiste2.core.KidPlayerPosition
import de.basecore.klangkiste2.core.KidTheme
import de.basecore.klangkiste2.core.ThemeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KidThemeEditorTest {

    @Test
    fun `preview state includes groups`() {
        val state = KidPreviewState
        assertTrue(state.showDice)
        assertEquals(900L, state.sleepSeconds)
        assertEquals(2700L, state.dailySeconds)
        assertEquals(80, state.battery)
        assertEquals(true, state.wifi)
    }

    @Test
    fun `editor hooks select and move items`() {
        var selected: KidPlayerItem? = null
        var moved: Pair<KidPlayerItem, KidPlayerPosition>? = null
        val hooks = KidEditorHooks(
            arranging = false,
            onSelect = { selected = it },
            onMove = { item, position -> moved = item to position }
        )
        hooks.onSelect(KidPlayerItem.NAVIGATION)
        hooks.onMove(KidPlayerItem.STATUS, KidPlayerPosition(10, 20))
        assertEquals(KidPlayerItem.NAVIGATION, selected)
        assertEquals(KidPlayerItem.STATUS, moved?.first)
        assertEquals(10, moved?.second?.x)
        assertEquals(20, moved?.second?.y)
    }

    @Test
    fun `theme icon color follows luminance`() {
        assertEquals(Color.Black, themeIconColor(Color.White))
        assertEquals(Color.White, themeIconColor(Color.Black))
    }
}

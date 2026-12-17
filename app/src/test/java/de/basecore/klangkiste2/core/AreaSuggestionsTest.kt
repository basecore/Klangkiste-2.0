package de.basecore.klangkiste2.core

import org.junit.Assert.*
import org.junit.Test

class AreaSuggestionsTest {
    private fun t(id: String, title: String, vararg areas: String) = AreaSuggestionInput(id, title, areas.toList())

    @Test fun groupsEpisodeTitlesOfSameSeries() {
        val result = AreaSuggestions.suggest(
            listOf(t("1", "Benjamin Blümchen – Folge 1: Der Zoo"), t("2", "Benjamin Blümchen - Folge 2"), t("3", "Grüffelo")),
            emptyList()
        )
        assertEquals(1, result.size)
        assertEquals("Benjamin Blümchen", result[0].name)
        assertEquals(setOf("1", "2"), result[0].trackIds.toSet())
        assertFalse(result[0].existingArea)
    }

    @Test fun groupsTrailingNumbers() {
        val result = AreaSuggestions.suggest(listOf(t("1", "Bibi Blocksberg 12 - Die Hexenreise"), t("2", "Bibi Blocksberg 13")), emptyList())
        assertEquals("Bibi Blocksberg", result.single().name)
    }

    @Test fun singleTrackGivesNoSuggestion() {
        assertTrue(AreaSuggestions.suggest(listOf(t("1", "Pettersson 1")), emptyList()).isEmpty())
    }

    @Test fun noSeriesNameGivesNoSuggestion() {
        assertTrue(AreaSuggestions.suggest(listOf(t("1", "Grüffelo"), t("2", "Pettersson")), emptyList()).isEmpty())
    }

    @Test fun genericNamesAreIgnored() {
        assertTrue(AreaSuggestions.suggest(listOf(t("1", "Folge 1"), t("2", "Folge 2")), emptyList()).isEmpty())
    }

    @Test fun existingAreaIsNotDuplicated() {
        val result = AreaSuggestions.suggest(
            listOf(t("1", "Conni 1", "Conni"), t("2", "Conni 2", "conni")),
            listOf("Conni")
        )
        assertTrue(result.isEmpty())
    }

    @Test fun onlyMissingTracksAreSuggestedForExistingArea() {
        val result = AreaSuggestions.suggest(
            listOf(t("1", "Conni 1", "Conni"), t("2", "Conni 2"), t("3", "Conni 3")),
            listOf("Conni")
        )
        assertEquals(listOf("2", "3"), result.single().trackIds)
        assertTrue(result.single().existingArea)
    }

    @Test fun groupingIgnoresCaseAndKeepsMostCommonSpelling() {
        val result = AreaSuggestions.suggest(listOf(t("1", "benjamin blümchen 1"), t("2", "Benjamin Blümchen 2")), emptyList())
        assertEquals(1, result.size)
        assertEquals("Benjamin Blümchen", result[0].name)
    }

    @Test fun invalidAreaNamesAreRejected() {
        assertTrue(AreaSuggestions.suggest(listOf(t("1", "A|B 1"), t("2", "A|B 2")), emptyList()).isEmpty())
    }
}

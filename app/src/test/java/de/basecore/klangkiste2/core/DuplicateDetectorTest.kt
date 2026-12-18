package de.basecore.klangkiste2.core

import org.junit.Assert.*
import org.junit.Test

class DuplicateDetectorTest {
    private val known = listOf(DuplicateDetector.Known("t1", "Conni im Zoo", listOf("01.mp3", "02.mp3"), listOf("content://a/1", "content://a/2")))

    @Test fun sameUriIsDuplicate() {
        val c = DuplicateDetector.Candidate("Anderer Titel", listOf("x.mp3"), listOf("content://a/2"))
        assertEquals("t1", DuplicateDetector.findExisting(c, known))
    }

    @Test fun sameTitleAndNamesIgnoringCaseAndOrderIsDuplicate() {
        val c = DuplicateDetector.Candidate(" conni  IM zoo ", listOf("02.MP3", "01.mp3"), listOf("content://b/9"))
        assertEquals("t1", DuplicateDetector.findExisting(c, known))
    }

    @Test fun sameFileNamesButDifferentTitleIsNotDuplicate() {
        val c = DuplicateDetector.Candidate("Conni auf dem Bauernhof", listOf("01.mp3", "02.mp3"), listOf("content://b/1"))
        assertNull(DuplicateDetector.findExisting(c, known))
    }

    @Test fun emptyCandidateIsNeverDuplicate() {
        assertNull(DuplicateDetector.findExisting(DuplicateDetector.Candidate("", emptyList(), emptyList()), known))
    }

    @Test fun repeatedEntriesInSameBatchAreFlagged() {
        val a = DuplicateDetector.Candidate("A", listOf("a.mp3"), emptyList())
        val b = DuplicateDetector.Candidate("B", listOf("b.mp3"), emptyList())
        assertEquals(setOf(2), DuplicateDetector.repeatedIndices(listOf(a, b, a.copy())))
    }
}

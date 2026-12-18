package de.basecore.klangkiste2.core

/** Erkennt bereits importierte Hörbücher anhand von Quell-URI oder Titel + Audiodateinamen. */
object DuplicateDetector {
    data class Known(val trackId: String, val title: String, val audioNames: List<String>, val audioUris: List<String>)
    data class Candidate(val title: String, val audioNames: List<String>, val audioUris: List<String>)

    private fun norm(text: String) = text.lowercase().trim().replace(Regex("""\s+"""), " ")

    fun key(title: String, audioNames: List<String>): String =
        norm(title) + "|" + audioNames.map { norm(it) }.filter { it.isNotEmpty() }.sorted().joinToString("/")

    /** Liefert den ID des bereits vorhandenen Hörbuchs oder null. */
    fun findExisting(candidate: Candidate, known: List<Known>): String? {
        val uris = candidate.audioUris.filter { it.isNotBlank() }.toSet()
        val candidateKey = key(candidate.title, candidate.audioNames)
        val hasNames = candidate.audioNames.any { it.isNotBlank() }
        return known.firstOrNull { k ->
            (uris.isNotEmpty() && k.audioUris.any { it in uris }) ||
                (hasNames && key(k.title, k.audioNames) == candidateKey)
        }?.trackId
    }

    /** Gibt die Indizes zurück, die innerhalb derselben Auswahl nur Wiederholungen eines früheren Eintrags sind. */
    fun repeatedIndices(candidates: List<Candidate>): Set<Int> {
        val seen = HashSet<String>()
        val out = HashSet<Int>()
        candidates.forEachIndexed { i, c ->
            val k = key(c.title, c.audioNames)
            if (c.audioNames.none { it.isNotBlank() }) return@forEachIndexed
            if (!seen.add(k)) out += i
        }
        return out
    }
}

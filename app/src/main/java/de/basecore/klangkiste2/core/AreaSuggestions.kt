package de.basecore.klangkiste2.core

data class AreaSuggestionInput(val trackId: String, val title: String, val existingAreas: List<String>)

data class AreaSuggestion(
    val name: String,
    val trackIds: List<String>,
    val titles: List<String>,
    val existingArea: Boolean
)

/** Schlägt Bereiche für Hörspiele mit gemeinsamem Serien- oder Titelnamen vor. Ändert selbst nichts. */
object AreaSuggestions {
    private val episodeMarker = Regex("""^(.+?)[\s,:–—-]*\b(?:folge|episode|teil|band|kapitel|nr\.?|no\.?)\s*\d+.*$""", RegexOption.IGNORE_CASE)
    private val trailingNumber = Regex("""^(.+?)\s+#?\d{1,3}(?:\s*[-–—:/.]\s*.*)?$""")
    private val separator = Regex("""^(.+?)\s+[-–—:]\s+.+$""")
    private val generic = setOf(
        "folge", "episode", "teil", "band", "kapitel", "track", "titel", "lied",
        "hörspiel", "hörbuch", "audio", "musik", "nr", "no"
    )

    private fun validName(n: String) =
        n.length in 3..60 && '|' !in n && n.any(Char::isLetter) && !n.last().isDigit() && n.lowercase() !in generic

    fun seriesName(title: String): String? {
        val t = title.replace(Regex("""\s+"""), " ").trim()
        val raw = episodeMarker.matchEntire(t)?.groupValues?.get(1)
            ?: trailingNumber.matchEntire(t)?.groupValues?.get(1)
            ?: separator.matchEntire(t)?.groupValues?.get(1)
            ?: return null
        val name = raw.trim(' ', ',', ':', '-', '–', '—', '.')
        return name.takeIf(::validName)
    }

    fun suggest(tracks: List<AreaSuggestionInput>, knownAreas: List<String>): List<AreaSuggestion> {
        val known = knownAreas.map { it.lowercase() }.toSet()
        val groups = linkedMapOf<String, MutableList<Pair<AreaSuggestionInput, String>>>()
        for (track in tracks) {
            val name = seriesName(track.title) ?: continue
            groups.getOrPut(name.lowercase()) { mutableListOf() }.add(track to name)
        }
        return groups.values.mapNotNull { members ->
            if (members.size < 2) return@mapNotNull null
            val display = members.groupingBy { it.second }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .first().key
            val candidates = members.map { it.first }
                .filter { t -> t.existingAreas.none { it.equals(display, ignoreCase = true) } }
                .sortedBy { it.title.lowercase() }
            if (candidates.isEmpty()) return@mapNotNull null
            AreaSuggestion(display, candidates.map { it.trackId }, candidates.map { it.title }, display.lowercase() in known)
        }.sortedBy { it.name.lowercase() }
    }
}

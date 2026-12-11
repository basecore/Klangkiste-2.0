package de.basecore.klangkiste2.core

/** Wählt ein Cover-Bild nur dann, wenn es sicher zur Audiodatei bzw. zum Ordner passt. */
object CoverMatcher {
    private val imageExt = setOf("jpg", "jpeg", "png", "webp")

    fun isImage(name: String) = name.substringAfterLast('.', "").lowercase() in imageExt
    private fun base(name: String) = name.substringBeforeLast('.', name).lowercase()
    private fun isTaf(name: String) = name.endsWith(".taf", ignoreCase = true)

    /**
     * 1. Bild mit gleichem Basisnamen wie eine Audiodatei der Gruppe.
     * 2. Sonst allgemeines Ordner-Bild (z. B. cover.jpg), aber nur wenn es nicht zu einer
     *    anderen Audiodatei im Ordner gehört und die Gruppe nicht eine von mehreren TAFs ist.
     */
    fun pick(imageNames: List<String>, groupAudioNames: List<String>, folderAudioNames: List<String>): String? {
        val images = imageNames.filter(::isImage).sortedBy { it.lowercase() }
        val groupBases = groupAudioNames.map(::base).toSet()
        images.firstOrNull { base(it) in groupBases }?.let { return it }
        if (groupAudioNames.any(::isTaf) && folderAudioNames.count(::isTaf) > 1) return null
        val folderBases = folderAudioNames.map(::base).toSet()
        return images.firstOrNull { base(it) !in folderBases }
    }
}

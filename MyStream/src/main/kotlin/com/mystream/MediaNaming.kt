package com.mystream

import java.text.Normalizer

/** Pure naming helpers, kept free of CloudStream types so they can be tested on their own. */
internal object MediaNaming {
    const val UNKNOWN_SUBTITLE = "Sub"

    private val languageWords = mapOf(
        "vietnamese" to "Vietnamese", "vietsub" to "Vietnamese", "tiengviet" to "Vietnamese",
        "vie" to "Vietnamese",
        "english" to "English", "eng" to "English",
        "french" to "French", "fre" to "French", "fra" to "French",
        "spanish" to "Spanish", "spa" to "Spanish",
        "german" to "German", "ger" to "German", "deu" to "German",
        "japanese" to "Japanese", "jpn" to "Japanese",
        "korean" to "Korean", "kor" to "Korean",
        "chinese" to "Chinese", "chi" to "Chinese", "zho" to "Chinese",
    )
    private val languageCodes = mapOf(
        "vi" to "Vietnamese", "vn" to "Vietnamese", "en" to "English", "fr" to "French",
        "es" to "Spanish", "de" to "German", "ja" to "Japanese", "ko" to "Korean",
        "zh" to "Chinese",
    )
    private val trailingNoise = setOf("asr", "sdh", "cc", "forced", "sub", "subs", "subtitle", "subtitles")
    private val separators = Regex("[^a-z0-9]+")
    private val regionSuffix = Regex("(?<![a-z0-9])(vi)[-_]vn$")

    private fun plain(value: String): String =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .trim()

    private fun stem(path: String): String = path.substringAfterLast('/').substringBeforeLast('.')

    /** Turns a catalog `lang` value such as "vi" or "Tiếng Việt" into the name CloudStream matches on. */
    fun languageName(value: String): String? {
        val key = plain(value)
        return languageCodes[key]
            ?: languageWords[key.replace(separators, "")]
            ?: languageCodes[key.replace(regionSuffix, "$1")]
    }

    /**
     * Detects the language from the end of a subtitle file name. [videoNames] are the videos of the
     * same item: their names are removed first, so "Rocky VI.srt" is not mistaken for Vietnamese.
     */
    fun subtitleLanguage(fileName: String, videoNames: List<String> = emptyList()): String {
        val full = plain(stem(fileName))
        val videoStem = videoNames.map { plain(stem(it)) }
            .filter { it.isNotBlank() && full.startsWith(it) }
            .filter { full.length == it.length || !full[it.length].isLetterOrDigit() }
            .maxByOrNull { it.length }
        val rest = full.removePrefix(videoStem.orEmpty()).replace(regionSuffix, "$1")

        val tokens = rest.split(separators).filter { it.isNotBlank() }
            .dropLastWhile { it in trailingNoise }
        val last = tokens.lastOrNull() ?: return UNKNOWN_SUBTITLE
        languageWords[last]?.let { return it }
        languageWords[tokens.takeLast(2).joinToString("")]?.let { return it }

        val code = languageCodes[last] ?: return UNKNOWN_SUBTITLE
        if (videoStem != null || tokens.size == 1) return code
        // Without a matching video, a bare " vi" or "-vi" may be a Roman numeral in the title.
        val before = rest.getOrNull(rest.lastIndexOf(last) - 1)
        return if (before != null && before in "._[(") code else UNKNOWN_SUBTITLE
    }

    /** Real frame height from Internet Archive metadata; the file name is only a fallback. */
    fun videoHeight(metadataHeight: Int, fileName: String): Int {
        if (metadataHeight > 0) return metadataHeight
        return Regex("(2160|1440|1080|720|480|360|240)p", RegexOption.IGNORE_CASE)
            .find(fileName)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }
}

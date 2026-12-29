package lk21.core

import org.jsoup.nodes.Element

internal object Text {
    val YEAR_IN_TITLE = Regex("""\(((?:19|20)\d{2})\)\s*$""")
    val QUALITY = Regex("""\b(HD|SD|CAM|HDTS|WEBDL|WEB-DL|BLURAY|2160p|1080p|720p|480p)\b""", RegexOption.IGNORE_CASE)

    fun clean(value: String?): String? =
        value?.replace('\u00a0', ' ')?.replace(Regex("""\s+"""), " ")?.trim()?.takeIf { it.isNotEmpty() }

    fun rating(value: String?): Double? =
        value?.replace(',', '.')?.trim()?.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 10.0 }

    fun poster(base: String, img: Element?): String? = img?.let { element ->
        listOf("data-src", "data-lazy-src", "data-original", "src")
            .firstNotNullOfOrNull { attr -> Urls.imageUrl(base, element.attr(attr).takeIf { it.isNotBlank() }) }
    }
}

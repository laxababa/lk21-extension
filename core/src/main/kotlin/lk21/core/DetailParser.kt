package lk21.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

class NotAMovieException(val type: ContentType) : RuntimeException(
    when (type) {
        ContentType.SERIES -> "Ini serial, bukan film."
        ContentType.ADULT -> "Konten dewasa tidak ditampilkan."
        else -> "Halaman ini tidak dikenali sebagai film."
    },
)

class DetailParser(private val base: String) {
    private val runtime = Regex("""\b(\d{1,2}h\s?\d{1,2}m|\d{1,2}h|\d{2,3}m(?:in)?)\b""")

    fun parse(document: Document): MovieDetail {
        val heading = document.selectFirst("h1") ?: throw NotAMovieException(ContentType.AMBIGUOUS)
        val title = Text.clean(heading.text()) ?: throw NotAMovieException(ContentType.AMBIGUOUS)

        // Related-film widgets contain other films' badges and genres; drop them before reading.
        val body = document.body().clone()
        body.select("h2, h3, h4").filter { it.text().contains(Regex("Terkait|You May Also", RegexOption.IGNORE_CASE)) }
            .forEach { header ->
                generateSequence(header.nextElementSibling()) { it.nextElementSibling() }.toList().forEach { it.remove() }
                header.remove()
            }
        body.select("nav, header, footer, aside, script, style, [class*=related]").forEach { it.remove() }

        val text = body.text()
        val genres = structuredGenres(document).ifEmpty { linkLabels(body, "/genre/") }
        val countries = field(body, "Negara")?.let { split(it) } ?: linkLabels(body, "/country/")
        val quality = body.select("span, div, li, a").map { it.ownText().trim() }
            .filter { it.length <= 8 && Text.QUALITY.matches(it) }.distinct().joinToString(" ").ifEmpty { null }
        // Per element: adjacent inline badges are glued together in the full page text.
        val runtimeText = body.getAllElements().firstNotNullOfOrNull { runtime.matchEntire(it.ownText().trim())?.value }

        val type = Classifier.classify(
            title = title,
            badges = "",
            genres = genres,
            links = body.select("a[href*=nontondrama]").map { it.attr("href") },
            hasEpisodeElement = body.selectFirst("span.episode") != null,
            hasRuntimeOrQuality = runtimeText != null || quality != null || field(body, "Release") != null,
        )
        if (type != ContentType.MOVIE) throw NotAMovieException(type)

        val ratingNode = body.selectFirst("[itemprop=ratingValue], [class*=rating] strong, [class*=rating] span")
        return MovieDetail(
            title = title,
            posterUrl = Urls.imageUrl(base, document.selectFirst("meta[property=og:image]")?.attr("content"))
                ?: Text.poster(base, body.selectFirst("[class*=poster] img, picture img")),
            synopsis = synopsis(body),
            releaseYear = Text.YEAR_IN_TITLE.find(title)?.groupValues?.get(1)?.toInt(),
            releaseDate = field(body, "Release")?.takeIf { it.matches(Regex("""\d{1,2} \p{L}{3,9} (19|20)\d{2}""")) },
            runtime = runtimeText,
            rating = Text.rating(ratingNode?.text())
                ?: Text.rating(Regex("""\b(\d(?:\.\d)?)\s+[\d.]+\s+pengguna""").find(text)?.groupValues?.get(1)),
            votes = field(body, "Votes")?.replace(".", "")?.replace(",", "")?.toLongOrNull(),
            quality = quality,
            genres = genres,
            countries = countries,
            directors = field(body, "Sutradara")?.let { split(it) }.orEmpty(),
            cast = field(body, "Bintang Film")?.let { split(it) }.orEmpty(),
            updated = field(body, "Updated"),
        )
    }

    /** Value of a "Label: value" line, taken from the smallest element that holds it. */
    private fun field(body: Element, label: String): String? {
        val line = Regex("""^${Regex.escape(label)}\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
        return body.getAllElements()
            .mapNotNull { element -> Text.clean(element.text())?.let { line.find(it) } }
            .minByOrNull { it.value.length }
            ?.groupValues?.get(1)?.let { Text.clean(it) }
    }

    /** JSON-LD genres belong to this film only, unlike menu links. */
    private fun structuredGenres(document: Document): List<String> =
        document.select("script[type=application/ld+json]")
            .firstNotNullOfOrNull { Regex("\"genre\"\\s*:\\s*\\[([^\\]]*)]").find(it.data()) }
            ?.let { split(it.groupValues[1].replace("\"", "")) }
            .orEmpty()

    private fun split(value: String) = value.split(',').mapNotNull { Text.clean(it) }.distinct()

    private fun linkLabels(body: Element, segment: String): List<String> =
        body.select("a[href*=$segment]").mapNotNull { Text.clean(it.text()) }.distinctBy { it.lowercase() }

    private fun synopsis(body: Element): String? {
        val boilerplate = Regex("""^(Nonton|Streaming|Subtitle|Sutradara|Bintang Film|Negara|Release|Updated|Votes)\b|\bLk21\b""", RegexOption.IGNORE_CASE)
        return body.select("p, [class*=synopsis], [itemprop=description]")
            .mapNotNull { Text.clean(it.ownText().ifBlank { it.text() }) }
            .filter { it.length >= 40 && !boilerplate.containsMatchIn(it) }
            .maxByOrNull { it.length }
            ?.substringBefore(" Budget: $")
    }
}

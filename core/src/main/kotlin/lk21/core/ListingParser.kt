package lk21.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Raw selectors of the live site are NOT verified, so cards are located structurally:
 * the largest ancestor of a detail link that still points to only that one film.
 */
class ListingParser(private val base: String) {
    private val runtime = Regex("""\b\d{1,2}:\d{2}\b""")
    private val leadingRating = Regex("""^[★\s]*(\d{1,2}(?:[.,]\d)?)(?=\s)""")
    private val pageTotal = Regex("""Halaman\s+(\d+)\s+dari\s+(\d+)""", RegexOption.IGNORE_CASE)

    fun parse(document: Document, page: Int): MoviePage {
        val root = document.selectFirst("main") ?: document.body()
        val cards = LinkedHashMap<String, Element>()
        for (link in root.select("a[href]")) {
            val path = Urls.detailPath(base, link.attr("href")) ?: continue
            val card = cardOf(link, path, root)
            val known = cards[path]
            // The same film can appear in a title-only widget and as a full card.
            if (known == null || card.select("img").size > known.select("img").size) cards[path] = card
        }
        val items = cards.mapNotNull { (path, card) -> item(path, card) }
        return MoviePage(items, hasNext(document, page))
    }

    private fun cardOf(link: Element, path: String, root: Element): Element {
        var node = link
        while (true) {
            val parent = node.parent() ?: return node
            if (parent === root) return node
            val others = parent.select("a[href]").mapNotNull { Urls.detailPath(base, it.attr("href")) }
            if (others.any { it != path }) return node
            node = parent
        }
    }

    private fun item(path: String, card: Element): MovieItem? {
        val img = card.selectFirst("img")
        val title = sequenceOf(
            card.selectFirst("h2, h3, h4")?.text(),
            img?.attr("alt"),
            img?.attr("title"),
            card.selectFirst("a[title]")?.attr("title"),
        ).mapNotNull { Text.clean(it) }.firstOrNull() ?: return null

        val genreText = card.select("[class*=genre], [itemprop=genre]").text()
        val fullText = Text.clean(spacedText(card)) ?: return null
        val badges = fullText.replace(title, " ").trim()
        val genres = Text.clean(genreText)?.split(Regex("""\s*[,/]\s*"""))?.filter { it.isNotBlank() }
            ?: trailingGenres(badges)

        val type = Classifier.classify(
            title = title,
            badges = badges,
            genres = genres + trailingGenres(badges),
            links = card.select("a[href]").map { it.attr("href") },
            hasEpisodeElement = card.selectFirst("span.episode") != null,
            hasRuntimeOrQuality = runtime.containsMatchIn(badges) || Text.QUALITY.containsMatchIn(badges),
        )
        if (type != ContentType.MOVIE) return null

        val year = Text.YEAR_IN_TITLE.find(title)?.groupValues?.get(1)?.toInt()
            ?: Regex("""-((?:19|20)\d{2})(?:-\d{1,2})?$""").find(path)?.groupValues?.get(1)?.toInt()
        return MovieItem(
            path = path,
            title = title,
            posterUrl = Text.poster(base, img),
            releaseYear = year,
            rating = Text.rating(leadingRating.find(badges)?.groupValues?.get(1)),
            genres = genres,
        )
    }

    /** Like text(), but adjacent inline badges ("HD""01:31") do not get glued together. */
    private fun spacedText(node: Node): String = when (node) {
        is TextNode -> node.text()
        else -> node.childNodes().joinToString(" ") { spacedText(it) }
    }

    /** Short facts about a page that produced no films, to show in the app's error. */
    fun diagnose(document: Document): String {
        val links = document.select("a[href]")
        val films = links.mapNotNull { Urls.detailPath(base, it.attr("href")) }.distinct().size
        val main = if (document.selectFirst("main") != null) 1 else 0
        val title = Text.clean(document.title())?.take(20) ?: "-"
        return "a=${links.size} film=$films main=$main img=${document.select("img").size} $title"
    }

    /** Words after the runtime, e.g. "7.5 2026 HD 01:31 Action, Crime". */
    private fun trailingGenres(badges: String): List<String> {
        val match = runtime.findAll(badges).lastOrNull() ?: return emptyList()
        return badges.substring(match.range.last + 1).split(',')
            .mapNotNull { Text.clean(it) }
            .filter { it.length <= 30 }
    }

    private fun hasNext(document: Document, page: Int): Boolean {
        pageTotal.find(document.text())?.let { return it.groupValues[1].toInt() < it.groupValues[2].toInt() }
        return document.select("a[href]").any {
            Urls.sourcePath(base, it.attr("href"))?.endsWith("/page/${page + 1}") == true
        }
    }
}

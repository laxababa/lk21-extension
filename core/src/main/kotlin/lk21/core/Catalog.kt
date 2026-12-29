package lk21.core

import org.jsoup.nodes.Document

object Catalog {
    const val LATEST = "/latest"
    const val POPULAR = "/populer"

    /** Only paths observed on the live site. Everything else is discovered from its links. */
    val SEED = listOf(
        FilterLink(FilterLink.Kind.GENRE, "Action", "/genre/action"),
        FilterLink(FilterLink.Kind.GENRE, "Horror", "/genre/horror"),
    )

    fun pagePath(listPath: String, page: Int): String {
        require(page >= 1) { "page must be >= 1" }
        return if (page == 1) listPath else "$listPath/page/$page"
    }

    /** Combined filters are not verified on the source, so more than one is refused. */
    fun choose(section: String, selected: List<FilterLink>): String {
        require(selected.size <= 1) { "Gabungan filter belum didukung. Pilih satu: genre, negara, ATAU tahun." }
        return selected.firstOrNull()?.path ?: section
    }

    fun discover(base: String, document: Document): List<FilterLink> =
        document.select("a[href]").mapNotNull { link ->
            val path = Urls.sourcePath(base, link.attr("href"))?.replace(Regex("""/page/\d+$"""), "")
                ?: return@mapNotNull null
            val label = Text.clean(link.text()) ?: return@mapNotNull null
            if (label.length > 30 || Classifier.isAdult(label, listOf(label))) return@mapNotNull null
            val kind = when {
                path.matches(Regex("""/genre/[a-z0-9-]+""")) -> FilterLink.Kind.GENRE
                path.matches(Regex("""/country/[a-z0-9-]+""")) -> FilterLink.Kind.COUNTRY
                path.matches(Regex("""/year/(19|20)\d{2}""")) -> FilterLink.Kind.YEAR
                label.matches(Regex("""(Rekomendasi|Rating.*|.*Komentar|.*Dikomentari)""", RegexOption.IGNORE_CASE)) &&
                    path.matches(Regex("""/[a-z-]+""")) -> FilterLink.Kind.SECTION
                else -> return@mapNotNull null
            }
            FilterLink(kind, label, path)
        }.distinctBy { it.path }

    fun merge(old: List<FilterLink>, new: List<FilterLink>): List<FilterLink> =
        (old + new).distinctBy { it.path }.sortedWith(compareBy({ it.kind }, { it.label }))

    fun encode(links: List<FilterLink>) = links.joinToString("\n") { "${it.kind}\t${it.label}\t${it.path}" }

    fun decode(value: String): List<FilterLink> = value.lines().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3 || !parts[2].matches(Regex("""(/[a-z0-9-]+){1,2}"""))) return@mapNotNull null
        val kind = FilterLink.Kind.entries.firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
        FilterLink(kind, parts[1], parts[2])
    }
}

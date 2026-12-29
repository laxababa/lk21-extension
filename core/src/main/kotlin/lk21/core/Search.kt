package lk21.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.nodes.Document
import java.net.URI

/**
 * The site's search page renders in the browser and names its JSON API in `data-search_url`.
 * Field names follow a public third-party scraper (aris0996/Layar-LK21); not confirmed live.
 */
object Search {
    private const val POSTER_BASE = "https://poster.assetsy.de/wp-content/uploads/"

    /** API address declared by the source page; https with a real domain name only. */
    fun apiUrl(document: Document): String? {
        val declared = document.selectFirst("[data-search_url]")?.attr("data-search_url")?.trim() ?: return null
        val uri = runCatching { URI(declared) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        if (uri.scheme != "https" || uri.userInfo != null) return null
        if (!host.contains('.') || host.matches(Regex("""[\d.]+""")) || host.contains(':')) return null
        return declared.trimEnd('/') + "/search.php"
    }

    fun parse(base: String, json: String, page: Int): MoviePage {
        val root = Json.parseToJsonElement(json) as? JsonObject
            ?: throw IllegalArgumentException("Hasil pencarian bukan objek JSON")
        val array = (root["data"] ?: root["items"]) as? JsonArray
            ?: throw IllegalArgumentException("JSON tanpa data: ${root.keys.joinToString()}")
        val entries = array.filterIsInstance<JsonObject>()
        val paths = entries.map { entry ->
            val slug = (entry.string("slug") ?: entry.string("url"))?.trimEnd('/')?.substringAfterLast('/')
            Urls.detailPath(base, slug?.let { "/$it" })
        }
        if (entries.isNotEmpty() && paths.all { it == null }) {
            throw IllegalArgumentException("Format hasil berubah: ${entries.first().keys.joinToString()}")
        }
        val items = entries.zip(paths).mapNotNull { (entry, path) ->
            if (path == null) return@mapNotNull null
            val title = Text.clean(entry.string("title") ?: entry.string("name")) ?: return@mapNotNull null
            val genres = (entry["genres"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
            val type = entry.string("type")?.lowercase()
            val series = (type != null && type != "movie") ||
                listOf("episode", "season", "is_series").any { truthy(entry[it]) } ||
                Regex("""\b(Series|Season \d+)\b""", RegexOption.IGNORE_CASE).containsMatchIn(title)
            if (series || Classifier.isAdult(title, genres)) return@mapNotNull null
            MovieItem(
                path = path,
                title = title,
                posterUrl = entry.string("poster")?.let { poster ->
                    Urls.imageUrl(base, if (poster.startsWith("http")) poster else POSTER_BASE + poster.removePrefix("/"))
                },
                releaseYear = entry.string("year")?.toIntOrNull(),
                rating = Text.rating(entry.string("rating")),
                genres = genres,
            )
        }.distinctBy { it.path }
        val total = (root.string("totalPages") ?: root.string("total_pages"))?.toIntOrNull()
        return MoviePage(items, total != null && page < total)
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

    private fun truthy(value: JsonElement?): Boolean = when (value) {
        null -> false
        is JsonPrimitive -> value.content !in setOf("", "0", "false", "null")
        is JsonArray -> value.isNotEmpty()
        is JsonObject -> value.isNotEmpty()
    }
}

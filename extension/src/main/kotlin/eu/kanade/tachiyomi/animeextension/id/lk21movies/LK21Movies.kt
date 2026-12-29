package eu.kanade.tachiyomi.animeextension.id.lk21movies

import android.app.Application
import android.content.Context
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimeUpdateStrategy
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.network.GET
import lk21.core.Catalog
import lk21.core.DetailParser
import lk21.core.FilterLink
import lk21.core.ListingParser
import lk21.core.MovieDetail
import lk21.core.MovieItem
import lk21.core.Search
import lk21.core.Urls
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException

class LK21Movies : AnimeHttpSource(), ConfigurableAnimeSource {
    override val name = "LK21 Movies"
    override val lang = "id"
    override val supportsLatest = true

    private val preferences by lazy {
        Injekt.get<Application>().getSharedPreferences("source_$id", Context.MODE_PRIVATE)
    }

    override val baseUrl: String
        get() = Urls.sanitizeBase(preferences.getString(PREF_BASE, null))

    override val client: OkHttpClient by lazy {
        network.client.newBuilder().addNetworkInterceptor(SourceInterceptor()).build()
    }

    private fun page(path: String): Request =
        GET(baseUrl + path, headers).newBuilder().tag(PageTag::class.java, PageTag).build()

    override fun animeDetailsRequest(anime: SAnime) = page(anime.url)

    override fun popularAnimeRequest(page: Int) = page(Catalog.pagePath(Catalog.POPULAR, page))
    override fun popularAnimeParse(response: Response) = listing(response)
    override fun latestUpdatesRequest(page: Int) = page(Catalog.pagePath(Catalog.LATEST, page))
    override fun latestUpdatesParse(response: Response) = listing(response)

    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request = visible {
        val text = query.trim()
        when {
            text.startsWith("https://") -> {
                val path = Urls.detailPath(baseUrl, text) ?: throw SourceError("URL film tidak dikenali")
                page(path).newBuilder().tag(String::class.java, DIRECT).build()
            }
            text.isNotEmpty() -> {
                val url = "$baseUrl/search".toHttpUrl().newBuilder().addQueryParameter("s", text).build()
                page("/search").newBuilder().url(url).tag(SearchQuery::class.java, SearchQuery(text, page)).build()
            }
            else -> filtered(page, filters)
        }
    }

    private fun filtered(page: Int, filters: AnimeFilterList): Request {
        var section = Catalog.POPULAR
        val selected = mutableListOf<FilterLink>()
        filters.filterIsInstance<LinkFilter>().forEach { filter ->
            val link = filter.selected() ?: return@forEach
            if (filter.isSection) section = link.path else selected += link
        }
        if (selected.size > 1) throw SourceError("Pilih satu saja: genre, negara, ATAU tahun")
        return page(Catalog.pagePath(Catalog.choose(section, selected), page))
    }

    override fun searchAnimeParse(response: Response): AnimesPage = visible {
        val search = response.request.tag(SearchQuery::class.java)
        when {
            search != null -> searchResults(response, search)
            response.request.tag(String::class.java) != DIRECT -> listing(response)
            else -> {
                val path = response.request.url.encodedPath.trimEnd('/')
                val detail = DetailParser(baseUrl).parse(document(response))
                AnimesPage(listOf(toAnime(detail).apply { url = path }), false)
            }
        }
    }

    /**
     * Calls the API named by the source page. It may be a third-party domain, so it gets
     * no cookies and no redirects: only the query, User-Agent and Referer.
     */
    private fun searchResults(response: Response, search: SearchQuery): AnimesPage {
        val referer = response.request.url.toString()
        val api = Search.apiUrl(document(response)) ?: throw SourceError("Alamat pencarian tidak ada di halaman")
        val url = api.toHttpUrl().newBuilder()
            .addQueryParameter("s", search.text)
            .addQueryParameter("page", search.page.toString())
            .build()
        val request = GET(url.toString(), headers.newBuilder().set("Referer", referer).build())
        val anonymous = network.client.newBuilder()
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        val body = anonymous.newCall(request).execute().use {
            if (!it.isSuccessful) throw SourceError("Pencarian: HTTP ${it.code} dari ${url.host}".take(80))
            it.body.string()
        }
        val result = Search.parse(baseUrl, body, search.page)
        return AnimesPage(result.items.map(::toEntry), result.hasNextPage)
    }

    private fun toEntry(movie: MovieItem) = SAnime.create().apply {
        url = movie.path
        title = movie.title
        thumbnail_url = movie.posterUrl
        genre = movie.genres.joinToString().ifEmpty { null }
    }

    private class SearchQuery(val text: String, val page: Int)

    private fun document(response: Response): Document = response.use {
        if (!it.isSuccessful) throw SourceError("HTTP ${it.code}")
        val body = it.body
        val mime = body.contentType()?.subtype
        if (mime != null && !mime.contains("html")) throw SourceError("Respons bukan HTML: $mime")
        Jsoup.parse(body.string(), it.request.url.toString())
    }

    private fun listing(response: Response): AnimesPage = visible { readListing(response) }

    /**
     * The app hides the text of ordinary exceptions behind a generic message, but shows
     * a short IOException message. Convert everything, including linkage errors.
     */
    private fun <T> visible(block: () -> T): T = try {
        block()
    } catch (e: IOException) {
        throw e
    } catch (e: Throwable) {
        throw SourceError("${e.javaClass.simpleName}: ${e.message}".take(80))
    }

    private class SourceError(message: String) : IOException(message)

    private fun readListing(response: Response): AnimesPage {
        val document = document(response)
        remember(Catalog.discover(baseUrl, document))
        val number = Regex("""/page/(\d+)""").find(response.request.url.encodedPath)?.groupValues?.get(1)?.toInt() ?: 1
        val parser = ListingParser(baseUrl)
        val result = parser.parse(document, number)
        if (result.items.isEmpty() && number == 1) {
            throw SourceError("0 film. ${parser.diagnose(document)}".take(80))
        }
        val animes = result.items.map(::toEntry)
        return AnimesPage(animes, result.hasNextPage)
    }

    override fun animeDetailsParse(response: Response): SAnime =
        visible { toAnime(DetailParser(baseUrl).parse(document(response))) }

    private fun toAnime(movie: MovieDetail) = SAnime.create().apply {
        title = movie.title
        thumbnail_url = movie.posterUrl
        genre = movie.genres.joinToString().ifEmpty { null }
        author = movie.directors.joinToString().ifEmpty { null }
        artist = movie.cast.joinToString().ifEmpty { null }
        description = buildString {
            movie.synopsis?.let { append(it).append("\n\n") }
            listOf(
                "Tahun" to movie.releaseYear,
                "Rilis" to movie.releaseDate,
                "Durasi" to movie.runtime,
                "Negara" to movie.countries.joinToString().ifEmpty { null },
                "Rating" to movie.rating?.let { r -> movie.votes?.let { "$r ($it suara)" } ?: "$r" },
                "Kualitas" to movie.quality,
                "Diperbarui" to movie.updated,
            ).forEach { (label, value) -> if (value != null) append("$label: $value\n") }
        }.trim()
        status = SAnime.COMPLETED
        update_strategy = AnimeUpdateStrategy.ONLY_FETCH_ONCE
        initialized = true
    }

    // Metadata only: no episode, no Play button, no video requests.
    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = emptyList()
    override fun episodeListParse(response: Response): List<SEpisode> = emptyList()
    override fun seasonListParse(response: Response): List<SAnime> = emptyList()
    override fun hosterListParse(response: Response): List<Hoster> = emptyList()

    private fun known(): List<FilterLink> =
        Catalog.merge(Catalog.SEED, Catalog.decode(preferences.getString(PREF_LINKS, "").orEmpty()))

    private fun remember(found: List<FilterLink>) {
        if (found.isEmpty()) return
        preferences.edit().putString(PREF_LINKS, Catalog.encode(Catalog.merge(known(), found))).apply()
    }

    private class LinkFilter(title: String, val links: List<FilterLink>, val isSection: Boolean) :
        AnimeFilter.Select<String>(title, (listOf("Semua") + links.map { it.label }).toTypedArray()) {
        fun selected(): FilterLink? = links.getOrNull(state - 1)
    }

    override fun getFilterList(): AnimeFilterList {
        val links = known()
        fun of(kind: FilterLink.Kind) = links.filter { it.kind == kind }
        val sections = listOf(
            FilterLink(FilterLink.Kind.SECTION, "Film Terbaru", Catalog.LATEST),
            FilterLink(FilterLink.Kind.SECTION, "Film Populer", Catalog.POPULAR),
        ) + of(FilterLink.Kind.SECTION)
        val filters = mutableListOf<AnimeFilter<*>>(
            AnimeFilter.Header("Pilih satu filter. Genre/negara/tahun mengabaikan Urutkan."),
            LinkFilter("Urutkan", sections, true),
        )
        listOf("Genre" to FilterLink.Kind.GENRE, "Negara" to FilterLink.Kind.COUNTRY, "Tahun" to FilterLink.Kind.YEAR)
            .forEach { (title, kind) ->
                if (of(kind).isNotEmpty()) filters += LinkFilter(title, of(kind), false)
            }
        return AnimeFilterList(filters)
    }

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        EditTextPreference(screen.context).apply {
            key = PREF_BASE
            title = "Alamat situs"
            summary = "Hanya https://tvNN.lk21official.cc. Ganti jika domain tv berpindah."
            setDefaultValue(Urls.DEFAULT_BASE)
        }.also(screen::addPreference)
    }

    private companion object {
        const val PREF_BASE = "base_url"
        const val PREF_LINKS = "discovered_links"
        const val DIRECT = "direct"
    }
}

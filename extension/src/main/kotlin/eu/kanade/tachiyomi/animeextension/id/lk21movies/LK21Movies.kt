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
import lk21.core.Urls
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

    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request {
        val text = query.trim()
        if (text.isNotEmpty()) {
            // Site search is unverified. Only a film link from this source can be opened.
            val path = Urls.detailPath(baseUrl, text)?.takeIf { text.startsWith("https://") }
                ?: throw UnsupportedOperationException(
                    "Pencarian judul belum didukung. Kosongkan kolom dan pakai Filter, atau tempel URL film.",
                )
            return page(path).newBuilder().tag(String::class.java, DIRECT).build()
        }
        var section = Catalog.POPULAR
        val selected = mutableListOf<FilterLink>()
        filters.filterIsInstance<LinkFilter>().forEach { filter ->
            val link = filter.selected() ?: return@forEach
            if (filter.isSection) section = link.path else selected += link
        }
        return page(Catalog.pagePath(Catalog.choose(section, selected), page))
    }

    override fun searchAnimeParse(response: Response): AnimesPage {
        if (response.request.tag(String::class.java) != DIRECT) return listing(response)
        val path = response.request.url.encodedPath.trimEnd('/')
        val detail = DetailParser(baseUrl).parse(document(response))
        return AnimesPage(listOf(toAnime(detail).apply { url = path }), false)
    }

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
        val animes = result.items.map { movie ->
            SAnime.create().apply {
                url = movie.path
                title = movie.title
                thumbnail_url = movie.posterUrl
                genre = movie.genres.joinToString().ifEmpty { null }
            }
        }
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

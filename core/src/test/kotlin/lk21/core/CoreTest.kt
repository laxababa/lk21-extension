package lk21.core

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CoreTest {
    private val base = Urls.DEFAULT_BASE
    private fun fixture(name: String) =
        Jsoup.parse(javaClass.getResource("/$name")!!.readText(), "$base/")
    private val page by lazy { ListingParser(base).parse(fixture("listing.html"), 1) }

    @Test fun listingKeepsOnlyFilmsInOrderWithoutDuplicates() = assertEquals(
        listOf("/the-internship-2026", "/zootopia-2-2025", "/esta-isla-2025", "/apollo-13-1995"),
        page.items.map { it.path },
    )

    @Test fun listingFields() {
        val first = page.items.first()
        assertEquals("The Internship (2026)", first.title)
        assertEquals(2026, first.releaseYear)
        assertEquals(7.5, first.rating!!, 0.001)
        assertEquals("https://poster.example/a.jpg", first.posterUrl)
        assertEquals(listOf("Action"), first.genres)
        assertEquals(true, page.hasNextPage)
    }

    @Test fun emptyAndMalformedPages() {
        assertEquals(0, ListingParser(base).parse(Jsoup.parse("<div><a href='/x-2025'"), 1).items.size)
        assertEquals(false, ListingParser(base).parse(Jsoup.parse("{\"not\":\"html\"}"), 1).hasNextPage)
    }

    @Test fun gluedBadgesAreStillRead() {
        val html = "<div><a href='/a-film-2025'><img alt='A Film (2025)'><span>7.5</span><span>2025</span>" +
            "<span>HD</span><span>01:31</span></a></div>"
        val film = ListingParser(base).parse(Jsoup.parse(html), 1).items.single()
        assertEquals(7.5, film.rating!!, 0.001)
    }

    @Test fun searchEndpointComesFromThePage() {
        fun api(value: String) = Search.apiUrl(Jsoup.parse("<body data-search_url='$value'>"))
        assertEquals("https://s.example/search.php", api("https://s.example/"))
        for (bad in listOf("http://s.example/", "https://127.0.0.1/", "https://localhost/", "javascript:x", "")) {
            assertNull(api(bad))
        }
        assertNull(Search.apiUrl(Jsoup.parse("<body>")))
    }

    @Test fun searchKeepsOnlyFilms() {
        val json = """{"totalPages":3,"data":[
            {"slug":"500-days-2009","title":"500 Days (2009)","type":"movie","year":2009,"rating":"7.7","poster":"a.jpg"},
            {"slug":"show-2020","title":"Show","type":"series"},
            {"slug":"other-2021","title":"Other","episode":4},
            {"slug":"bad-2022","title":"Bad","genres":["vivamax"]}]}"""
        val result = Search.parse(base, json, 1)
        assertEquals(listOf("/500-days-2009"), result.items.map { it.path })
        assertEquals("https://poster.assetsy.de/wp-content/uploads/a.jpg", result.items[0].posterUrl)
        assertEquals(true, result.hasNextPage)
        assertEquals(0, Search.parse(base, """{"data":[]}""", 1).items.size)
    }

    @Test fun searchReportsUnexpectedShapes() {
        for (bad in listOf("<html>", "[]", """{"x":1}""", """{"data":[{"foo":1}]}""")) {
            assertThrows(Exception::class.java) { Search.parse(base, bad, 1) }
        }
    }

    @Test fun nextPageFromLink() = assertEquals(
        true, ListingParser(base).parse(Jsoup.parse("<a href='/latest/page/3'>3</a>"), 2).hasNextPage,
    )

    @Test fun detailFields() {
        val d = DetailParser(base).parse(fixture("detail.html"))
        assertEquals("Sister (2026)", d.title)
        assertEquals("1h 27m", d.runtime)
        assertEquals(listOf("Crime", "Thriller"), d.genres)
        assertEquals(listOf("South Korea"), d.countries)
        assertEquals(listOf("Jin Sung-moon"), d.directors)
        assertEquals(listOf("Jung Zi-so", "Lee Soo-hyuk"), d.cast)
        assertEquals(5.7, d.rating!!, 0.001)
        assertEquals(8379L, d.votes)
        assertEquals("28 Jan 2026", d.releaseDate)
        assertEquals("1080p", d.quality)
        assertEquals("Contoh sinopsis & uraian cerita yang cukup panjang untuk diambil sebagai sinopsis film ini.", d.synopsis)
    }

    @Test fun structuredGenresWinOverMenuLinks() {
        val html = """<h1>Film (2020)</h1><span>1h 2m</span><a href="/genre/vivamax">vivamax</a>
            <script type="application/ld+json">{"genre":["Mystery","Horror"]}</script>"""
        assertEquals(listOf("Mystery", "Horror"), DetailParser(base).parse(Jsoup.parse(html)).genres)
    }

    @Test fun missingMetadataStaysNull() {
        val d = DetailParser(base).parse(Jsoup.parse("<h1>Film (2020)</h1><p>Release: segera</p>"))
        assertNull(d.releaseDate)
        assertNull(d.rating)
        assertNull(d.posterUrl)
        assertNull(d.synopsis)
    }

    @Test fun detailRejectsNonMovies() {
        fun type(html: String) =
            assertThrows(NotAMovieException::class.java) { DetailParser(base).parse(Jsoup.parse(html)) }.type
        assertEquals(ContentType.SERIES, type("<h1>X Season 2</h1><span>45m</span>"))
        assertEquals(ContentType.SERIES, type("<h1>X</h1><a href='https://s.nontondrama.my/x'>go</a>"))
        assertEquals(ContentType.ADULT, type("<h1>X</h1><span>1h 2m</span><a href='/genre/dewasa'>Dewasa</a>"))
        assertEquals(ContentType.AMBIGUOUS, type("<p>404</p>"))
    }

    @Test fun mirrorsAndUnsafeUrls() {
        assertEquals("https://tv15.lk21official.cc", Urls.sanitizeBase("https://tv15.lk21official.cc/x"))
        for (bad in listOf("http://tv14.lk21official.cc", "https://evil.example",
            "https://tv14.lk21official.cc.evil.example", "https://a@tv14.lk21official.cc", "file:///etc/passwd", "")) {
            assertEquals(Urls.DEFAULT_BASE, Urls.sanitizeBase(bad))
        }
        for (bad in listOf("javascript:alert(1)", "file:///a-2025", "https://evil.example/a-2025",
            "/a-2025?x=1", "data:text/html,x")) assertNull(Urls.detailPath(base, bad))
        assertEquals("/a-2025", Urls.detailPath(base, "//tv14.lk21official.cc/a-2025/"))
        assertNull(Urls.imageUrl(base, "javascript:alert(1)"))
    }

    @Test fun discoveryUsesOnlySiteLinks() {
        val links = Catalog.discover(base, fixture("listing.html"))
        assertEquals(
            listOf("/genre/action", "/genre/comedy", "/country/japan", "/year/2025", "/rekomendasi"),
            links.map { it.path },
        )
        assertEquals(links, Catalog.decode(Catalog.encode(links)))
        assertEquals(0, Catalog.decode("GENRE\tx\thttps://evil.example\njunk").size)
    }

    @Test fun filtersAndPagination() {
        val genre = Catalog.SEED.first()
        assertEquals("/genre/action/page/3", Catalog.pagePath(Catalog.choose("/latest", listOf(genre)), 3))
        assertEquals("/latest", Catalog.pagePath(Catalog.choose("/latest", emptyList()), 1))
        assertThrows(IllegalArgumentException::class.java) { Catalog.choose("/latest", Catalog.SEED) }
    }
}

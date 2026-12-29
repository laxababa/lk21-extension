package lk21.core

enum class ContentType { MOVIE, SERIES, ADULT, AMBIGUOUS }

data class MovieItem(
    val path: String,
    val title: String,
    val posterUrl: String?,
    val releaseYear: Int?,
    val rating: Double?,
    val genres: List<String>,
)

data class MovieDetail(
    val title: String,
    val posterUrl: String?,
    val synopsis: String?,
    val releaseYear: Int?,
    val releaseDate: String?,
    val runtime: String?,
    val rating: Double?,
    val votes: Long?,
    val quality: String?,
    val genres: List<String>,
    val countries: List<String>,
    val directors: List<String>,
    val cast: List<String>,
    val updated: String?,
)

data class MoviePage(val items: List<MovieItem>, val hasNextPage: Boolean)

/** A link the site itself published; [path] has no trailing slash or page suffix. */
data class FilterLink(val kind: Kind, val label: String, val path: String) {
    enum class Kind { GENRE, COUNTRY, YEAR, SECTION }
}

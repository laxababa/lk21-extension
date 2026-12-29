package lk21.core

object Classifier {
    private val EPISODE_BADGE = Regex("""\bEPS?\.?\s*\d+|\bEpisode\s+\d+|\bS\.\s?\d+\b""", RegexOption.IGNORE_CASE)
    private val SEASON_TITLE = Regex("""\bSeason\s+\d+""", RegexOption.IGNORE_CASE)
    private val SERIES_URL = Regex("""nontondrama|/(?:latest-)?series(?:/|$)""", RegexOption.IGNORE_CASE)
    private val ADULT_GENRE = Regex("""\b(dewasa|adult|erotic|erotis|hentai|jav|semi|porn)\b|18\+""", RegexOption.IGNORE_CASE)
    private val ADULT_LABEL = Regex("""\b(vivamax|vmx)\b""", RegexOption.IGNORE_CASE)

    fun isAdult(title: String, genres: List<String>): Boolean =
        ADULT_LABEL.containsMatchIn(title) ||
            genres.any { ADULT_GENRE.containsMatchIn(it) || ADULT_LABEL.containsMatchIn(it) }

    /**
     * [badges] is card text with the title removed. A movie needs positive evidence
     * (a runtime or quality label); absence of an episode marker is not enough.
     */
    fun classify(
        title: String,
        badges: String,
        genres: List<String>,
        links: List<String>,
        hasEpisodeElement: Boolean,
        hasRuntimeOrQuality: Boolean,
    ): ContentType = when {
        isAdult(title, genres) -> ContentType.ADULT
        hasEpisodeElement ||
            EPISODE_BADGE.containsMatchIn(badges) ||
            SEASON_TITLE.containsMatchIn(title) ||
            links.any { SERIES_URL.containsMatchIn(it) } -> ContentType.SERIES
        hasRuntimeOrQuality -> ContentType.MOVIE
        else -> ContentType.AMBIGUOUS
    }
}

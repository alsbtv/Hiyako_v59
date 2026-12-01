package com.hiyako.app.data

enum class SortKey { RELEVANCE, NAME, YEAR, RATING }

enum class StatusFilter { ALL, AIRING, FINISHED }

/**
 * Library filter state. Genres and tags hold ORIGINAL AniList names.
 * The library caps genres at [MAX_GENRES]; tags have no cap.
 */
data class LibraryFilter(
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val sort: SortKey = SortKey.RELEVANCE,
    val status: StatusFilter = StatusFilter.ALL
) {
    val activeCount: Int
        get() = genres.size + tags.size + (if (status != StatusFilter.ALL) 1 else 0) + (if (sort != SortKey.RELEVANCE) 1 else 0)

    companion object {
        const val MAX_GENRES = 5
    }
}

object LibraryQuery {
    /** A term matches when the anime lists it as a genre or as a tag. */
    private fun hasTerm(a: Anime, term: String): Boolean = term in a.genres || term in a.tags

    private fun sorted(list: List<Anime>, key: SortKey): List<Anime> = when (key) {
        SortKey.NAME -> list.sortedBy { it.title.lowercase() }
        SortKey.YEAR -> list.sortedByDescending { it.year }
        else -> list.sortedByDescending { it.score }
    }

    fun run(query: String, filter: LibraryFilter, showAdult: Boolean): List<Anime> {
        val q = query.trim()
        var list = Catalog.everything().filter { a ->
            (showAdult || !a.adult) &&
                filter.genres.all { hasTerm(a, it) } &&
                filter.tags.all { hasTerm(a, it) }
        }
        list = when (filter.status) {
            StatusFilter.AIRING -> list.filter { it.status == "On Going" }
            StatusFilter.FINISHED -> list.filter { it.status == "Completed" }
            StatusFilter.ALL -> list
        }
        if (q.isEmpty()) {
            return sorted(list, filter.sort)
        }
        val scored = list.map { it to matchScore(it, q) }.filter { it.second > 0 }
        return if (filter.sort == SortKey.RELEVANCE) {
            scored.sortedByDescending { it.second }.map { it.first }
        } else {
            sorted(scored.map { it.first }, filter.sort)
        }
    }
}

package com.hiyako.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

/** One genre or tag. [name] is always the original AniList name. */
data class Term(val name: String, val category: String = "", val adult: Boolean = false)

enum class TaxonomySource { NETWORK, CACHE }

sealed interface TaxonomyState {
    object Loading : TaxonomyState
    data class Ready(val genres: List<Term>, val tags: List<Term>, val source: TaxonomySource) : TaxonomyState

    /** Nothing could be loaded; [genres] is the local fallback so filters still work. */
    data class Error(val message: String, val genres: List<Term>) : TaxonomyState
}

object TaxonomyRepository {
    private const val KEY = "taxonomy_v1"
    private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L
    private const val QUERY = "query { GenreCollection MediaTagCollection { name category isAdult } }"

    private val mutableState = MutableStateFlow<TaxonomyState>(TaxonomyState.Loading)
    val state: StateFlow<TaxonomyState> = mutableState.asStateFlow()

    private var job: Job? = null

    /** Starts loading once; later calls do nothing while a load is running or finished. */
    fun ensureLoaded() {
        if (job != null) return
        job = AppScope.scope.launch { load(force = false) }
    }

    /** Forces a new download, for example after an error. */
    fun refresh() {
        job?.cancel()
        mutableState.value = TaxonomyState.Loading
        job = AppScope.scope.launch { load(force = true) }
    }

    private suspend fun load(force: Boolean) {
        val cached = readCache()
        if (cached != null) mutableState.value = cached
        val fresh = LocalCache.ageMillis(KEY) < MAX_AGE_MS
        if (cached != null && fresh && !force) return
        try {
            val data = AniListApi.query(QUERY)
            val parsed = parse(data)
            LocalCache.put(KEY, data.toString())
            mutableState.value = TaxonomyState.Ready(parsed.first, parsed.second, TaxonomySource.NETWORK)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cached == null) {
                mutableState.value = TaxonomyState.Error(e.message ?: "network error", localGenres())
            }
        }
    }

    private fun readCache(): TaxonomyState.Ready? {
        val text = LocalCache.get(KEY) ?: return null
        return try {
            val parsed = parse(JSONObject(text))
            if (parsed.first.isEmpty()) null else TaxonomyState.Ready(parsed.first, parsed.second, TaxonomySource.CACHE)
        } catch (e: JSONException) {
            null
        }
    }

    private fun parse(data: JSONObject): Pair<List<Term>, List<Term>> {
        val genreArray = data.optJSONArray("GenreCollection")
        val tagArray = data.optJSONArray("MediaTagCollection")
        val genres = (genreArray?.strings() ?: emptyList())
            .map { Term(it, adult = it == "Hentai") }
            .sortedBy { it.name }
        val tags = (tagArray?.objects() ?: emptyList())
            .mapNotNull { o ->
                val name = o.str("name") ?: return@mapNotNull null
                Term(name, o.str("category") ?: "", o.bool("isAdult"))
            }
            .sortedBy { it.name }
        return Pair(genres, tags)
    }

    private fun localGenres(): List<Term> = Catalog.localGenres().map { Term(it) }
}

package com.hiyako.app.data

import android.util.Log
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

/**
 * Single door to the anime catalog.
 * It starts with the local Seed list so the app is never empty, then AniList enriches the Seed titles
 * (posters, banners, tags, score, next episode) and adds the most popular titles.
 * Everything downloaded is kept in the local cache; nothing about the user is sent.
 */
object Catalog {
    private const val KEY = "catalog_v2"
    private const val MAX_AGE_MS = 24L * 60L * 60L * 1000L
    private const val POPULAR_COUNT = 50
    private const val TAG = "Catalog"
    private const val SEED_CHUNK = 8

    private const val FRAGMENT = "fragment M on Media { id idMal title { romaji english native } seasonYear season format status episodes " +
        "averageScore popularity favourites genres tags { name rank isMediaSpoiler } description(asHtml: false) " +
        "studios(isMain: true) { nodes { name } } countryOfOrigin isAdult " +
        "coverImage { extraLarge large color } bannerImage " +
        "nextAiringEpisode { episode airingAt timeUntilAiring } startDate { year } }"

    private fun copyInto(target: JSONObject, source: JSONObject) {
        val keys = source.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            target.put(k, source.get(k))
        }
    }

    private val mutable = MutableStateFlow<List<Anime>>(Seed.anime)

    /** Live list; screens collect this so they redraw when AniList data arrives. */
    val all: StateFlow<List<Anime>> = mutable.asStateFlow()

    private val mutableLoading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = mutableLoading.asStateFlow()

    private val mutableError = MutableStateFlow<String?>(null)

    /** Message of the last failed download, or null. The app keeps working with what it has. */
    val error: StateFlow<String?> = mutableError.asStateFlow()

    private var job: Job? = null

    fun everything(): List<Anime> = mutable.value

    fun byId(id: String): Anime? = mutable.value.firstOrNull { it.id == id }

    /** Genre names present in the local catalog, used when AniList taxonomy is not available. */
    fun localGenres(): List<String> = everything().flatMap { it.genres }.distinct().sorted()

    /** Starts loading once. Later calls do nothing while a load is running or finished. */
    fun ensureLoaded() {
        if (job != null) return
        job = AppScope.scope.launch { load(force = false) }
    }

    /** Forces a new download, for example after an error. */
    fun refresh() {
        job?.cancel()
        job = AppScope.scope.launch { load(force = true) }
    }

    private suspend fun load(force: Boolean) {
        val cached = LocalCache.get(KEY)
        if (cached != null) {
            val parsed = parseOrNull(cached)
            if (parsed != null) mutable.value = parsed
        }
        val fresh = LocalCache.ageMillis(KEY) < MAX_AGE_MS
        if (cached != null && fresh && !force && mutable.value.size > Seed.anime.size) return
        mutableLoading.value = true
        try {
            // Two independent requests: if one fails the other still fills the catalog.
            val data = JSONObject()
            var problem: Exception? = null
            // AniList refuses queries above complexity 500 (about 37 per title), so the Seed titles go in chunks.
            val seeds = Seed.anime
            for (start in seeds.indices step SEED_CHUNK) {
                try {
                    val end = minOf(start + SEED_CHUNK, seeds.size)
                    val vars = JSONObject()
                    val decl = StringBuilder()
                    val body = StringBuilder()
                    for (i in start until end) {
                        vars.put("s$i", seeds[i].title)
                        decl.append("\$s$i: String, ")
                        body.append("s$i: Media(search: \$s$i, type: ANIME, sort: POPULARITY_DESC) { ...M } ")
                    }
                    val query = "query (${decl.toString().trimEnd(',', ' ')}) { $body } $FRAGMENT"
                    copyInto(data, AniListApi.query(query, vars))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    problem = problem ?: e
                    Log.w(TAG, "seed enrichment chunk at $start failed: ${e.message}")
                }
            }
            try {
                val query = "query { pop: Page(perPage: $POPULAR_COUNT) { " +
                    "media(type: ANIME, sort: POPULARITY_DESC, isAdult: false) { ...M } } } $FRAGMENT"
                copyInto(data, AniListApi.query(query))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = problem ?: e
                Log.w(TAG, "popular list failed: ${e.message}")
            }
            if (data.length() == 0) throw (problem ?: IOException("empty response"))
            val merged = merge(data)
            LocalCache.put(KEY, data.toString())
            mutable.value = merged
            mutableError.value = problem?.message
            Log.i(TAG, "catalog loaded: ${merged.size} titles, problem=${problem?.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mutableError.value = e.message ?: "network error"
            Log.w(TAG, "catalog load failed: ${e.message}")
        } finally {
            mutableLoading.value = false
        }
    }

    private fun parseOrNull(text: String): List<Anime>? = try {
        merge(JSONObject(text))
    } catch (e: JSONException) {
        null
    }

    private fun merge(data: JSONObject): List<Anime> {
        val seeds = Seed.anime
        val usedIds = HashSet<Int>()
        val out = ArrayList<Anime>(seeds.size + POPULAR_COUNT)
        for (i in seeds.indices) {
            val seed = seeds[i]
            val m = data.optJSONObject("s$i")
            val year = m?.optJSONObject("startDate")?.int("year")
            if (m == null || year == null || kotlin.math.abs(year - seed.year) > 1) {
                out.add(seed)
                continue
            }
            usedIds.add(m.optInt("id"))
            out.add(enrich(seed, m))
        }
        val pop = data.optJSONObject("pop")?.optJSONArray("media")?.objects() ?: emptyList()
        for (m in pop) {
            val id = m.optInt("id")
            if (id == 0 || id in usedIds) continue
            usedIds.add(id)
            out.add(fromRemote(m))
        }
        return out
    }

    private fun tagNames(m: JSONObject): List<String> {
        val arr = m.optJSONArray("tags") ?: return emptyList()
        return arr.objects()
            .filter { !it.bool("isMediaSpoiler") && it.optInt("rank") >= 50 }
            .sortedByDescending { it.optInt("rank") }
            .mapNotNull { it.str("name") }
            .take(12)
    }

    private fun poster(m: JSONObject): String {
        val c = m.optJSONObject("coverImage") ?: return ""
        return c.str("extraLarge") ?: c.str("large") ?: ""
    }

    private fun hoursUntil(m: JSONObject): Long {
        val n = m.optJSONObject("nextAiringEpisode") ?: return 0L
        val secs = n.optLong("timeUntilAiring", 0L)
        return if (secs <= 0L) 0L else (secs + 3599L) / 3600L
    }

    private fun enrich(seed: Anime, m: JSONObject): Anime {
        val next = m.optJSONObject("nextAiringEpisode")
        val score = m.int("averageScore")
        return seed.copy(
            anilistId = m.optInt("id"),
            malId = m.int("idMal") ?: 0,
            poster = poster(m),
            banner = m.str("bannerImage") ?: "",
            tags = tagNames(m),
            al = if (score != null && score > 0) score / 10.0 else seed.al,
            nextEp = next?.optInt("episode") ?: 0,
            nextEpAt = (next?.optLong("airingAt") ?: 0L) * 1000L,
            nextEpHours = if (next != null) hoursUntil(m) else seed.nextEpHours
        )
    }

    private fun fromRemote(m: JSONObject): Anime {
        val titles = m.optJSONObject("title")
        val romaji = titles?.str("romaji") ?: titles?.str("english") ?: "?"
        val english = titles?.str("english") ?: romaji
        val native = titles?.str("native") ?: romaji
        val score = m.int("averageScore") ?: 0
        val next = m.optJSONObject("nextAiringEpisode")
        val colors = colorsFrom(m.optJSONObject("coverImage")?.str("color"))
        val studio = m.optJSONObject("studios")?.optJSONArray("nodes")?.objects()?.firstOrNull()?.str("name") ?: ""
        return Anime(
            id = "al" + m.optInt("id"),
            title = romaji,
            jp = native,
            alt = english,
            year = m.int("seasonYear") ?: m.optJSONObject("startDate")?.int("year") ?: 0,
            season = (m.str("season") ?: "").lowercase().replaceFirstChar { it.uppercase() },
            type = formatLabel(m.str("format")),
            status = statusLabel(m.str("status")),
            mal = 0.0,
            al = score / 10.0,
            votes = m.optInt("popularity"),
            likes = m.optInt("favourites"),
            episodes = m.int("episodes") ?: 0,
            genres = m.optJSONArray("genres")?.strings() ?: emptyList(),
            synopsisEn = cleanText(m.str("description") ?: ""),
            synopsisAr = "",
            studio = studio,
            country = countryName(m.str("countryOfOrigin")),
            colorA = colors.first,
            colorB = colors.second,
            motif = native.take(2),
            dow = 0,
            nextEpHours = hoursUntil(m),
            adult = m.bool("isAdult"),
            dub = false,
            anilistId = m.optInt("id"),
            malId = m.int("idMal") ?: 0,
            poster = poster(m),
            banner = m.str("bannerImage") ?: "",
            tags = tagNames(m),
            nextEp = next?.optInt("episode") ?: 0,
            nextEpAt = (next?.optLong("airingAt") ?: 0L) * 1000L
        )
    }

    private fun formatLabel(f: String?): String = when (f) {
        "TV", "TV_SHORT" -> "TV"
        "MOVIE" -> "Movie"
        "OVA" -> "OVA"
        "ONA" -> "ONA"
        "SPECIAL" -> "Special"
        "MUSIC" -> "Music"
        else -> "TV"
    }

    private fun statusLabel(s: String?): String = when (s) {
        "RELEASING" -> "On Going"
        "NOT_YET_RELEASED" -> "Upcoming"
        else -> "Completed"
    }

    private fun countryName(c: String?): String = when (c) {
        "JP" -> "Japan"
        "KR" -> "Korea"
        "CN" -> "China"
        "TW" -> "Taiwan"
        null -> ""
        else -> c
    }

    /** AniList gives one cover color like "#e45d5d"; the second color is the same one darkened. */
    private fun colorsFrom(hex: String?): Pair<Long, Long> {
        val fallback = Pair(0xFF37474FL, 0xFF0B0F12L)
        if (hex == null || hex.length != 7 || hex[0] != '#') return fallback
        val rgb = hex.substring(1).toLongOrNull(16) ?: return fallback
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        val a = 0xFF000000L or (r shl 16) or (g shl 8) or b
        val dark = 0xFF000000L or ((r * 30 / 100) shl 16) or ((g * 30 / 100) shl 8) or (b * 30 / 100)
        return Pair(a, dark)
    }

    private fun cleanText(s: String): String = s
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]*>"), "")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#039;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}

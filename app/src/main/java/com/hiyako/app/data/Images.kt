package com.hiyako.app.data

/**
 * Image links per anime, taken from trusted sources (AniList CDN).
 * Order of lookup: the manual maps below first, then the link stored on the Anime itself
 * (filled by the real data engine). An empty result means no link: the app shows the colored placeholder.
 * Fill the maps with lines like:  "frieren" to "https://...jpg",
 */
object Pics {
    private val banners: Map<String, String> = mapOf(
    )

    private val posters: Map<String, String> = mapOf(
    )

    fun banner(id: String): String {
        val manual = banners[id].orEmpty()
        if (manual.isNotEmpty()) return manual
        val a = Catalog.byId(id) ?: return ""
        return a.banner.ifEmpty { a.poster }
    }

    fun poster(id: String): String {
        val manual = posters[id].orEmpty()
        if (manual.isNotEmpty()) return manual
        val a = Catalog.byId(id) ?: return ""
        return a.poster.ifEmpty { a.banner }
    }

    fun gallery(id: String): List<String> = listOf(banner(id), poster(id)).filter { it.isNotEmpty() }.distinct()
}

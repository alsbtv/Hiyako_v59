package com.hiyako.app.data

/**
 * Single door to the local catalog. Screens and repositories read anime through here,
 * so replacing the seed data with the real data engine later changes only this file.
 */
object Catalog {
    fun everything(): List<Anime> = Seed.anime

    fun byId(id: String): Anime? = Seed.anime(id)

    /** Genre names present in the local catalog, used when AniList taxonomy is not available. */
    fun localGenres(): List<String> = everything().flatMap { it.genres }.distinct().sorted()
}

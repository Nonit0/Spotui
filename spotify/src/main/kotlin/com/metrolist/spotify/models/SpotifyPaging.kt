package com.metrolist.spotify.models

import kotlinx.serialization.Serializable

@Serializable
data class SpotifyPaging<T>(
    val items: List<T> = emptyList(),
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0,
    val next: String? = null,
    val previous: String? = null,
    val href: String? = null,
    /** Items the server sent, before dropping the ones that could not be parsed (0 = unknown). */
    val rawCount: Int = 0,
) {
    /** How far this page advances the offset. */
    val consumed: Int get() = maxOf(rawCount, items.size)
}

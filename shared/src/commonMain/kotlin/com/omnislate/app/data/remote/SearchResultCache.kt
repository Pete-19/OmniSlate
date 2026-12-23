package com.omnislate.app.data.remote

import com.omnislate.app.platform.PlatformLock

/**
 * Bound both the number of distinct queries and the number of rows retained.
 * A single search can contain hundreds of printings. Never hold the lock across HTTP.
 */
class SearchResultCache<T>(private val maxQueries: Int, private val maxRows: Int) {
    private val lock = PlatformLock()
    private val results = LinkedHashMap<String, List<T>>()
    private var rows = 0

    init {
        require(maxQueries > 0 && maxRows > 0)
    }

    operator fun get(query: String): List<T>? = lock.withLock {
        val value = results.remove(query) ?: return@withLock null
        results[query] = value // Move to most-recently-used tail
        value
    }

    operator fun set(query: String, value: List<T>) = lock.withLock {
        rows -= results.remove(query)?.size ?: 0
        if (value.isEmpty() || value.size > maxRows) return@withLock
        results[query] = value
        rows += value.size
        val entries = results.entries.iterator()
        while (results.size > maxQueries || rows > maxRows) {
            rows -= entries.next().value.size
            entries.remove()
        }
    }
}

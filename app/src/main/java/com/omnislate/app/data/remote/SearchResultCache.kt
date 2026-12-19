package com.omnislate.app.data.remote

/**
 * Bound both the number of distinct queries and the number of rows retained.
 * A single search can contain hundreds of printings. Never hold the lock across HTTP.
 */
internal class SearchResultCache<T>(private val maxQueries: Int, private val maxRows: Int) {
    private val results = LinkedHashMap<String, List<T>>(16, 0.75f, true)
    private var rows = 0

    init {
        require(maxQueries > 0 && maxRows > 0)
    }

    @Synchronized
    operator fun get(query: String): List<T>? = results[query]

    @Synchronized
    operator fun set(query: String, value: List<T>) {
        rows -= results.remove(query)?.size ?: 0
        if (value.isEmpty() || value.size > maxRows) return
        results[query] = value
        rows += value.size
        val entries = results.entries.iterator()
        while (results.size > maxQueries || rows > maxRows) {
            rows -= entries.next().value.size
            entries.remove()
        }
    }
}

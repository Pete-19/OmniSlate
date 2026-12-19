package com.omnislate.app

import com.omnislate.app.data.remote.SearchResultCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchResultCacheTest {
    @Test fun recentlyReadQueriesSurviveEviction() {
        val cache = SearchResultCache<Int>(2, 10)
        cache["a"] = listOf(1)
        cache["b"] = listOf(2)
        assertEquals(listOf(1), cache["a"])
        cache["c"] = listOf(3)
        assertNull(cache["b"])
        assertEquals(listOf(1), cache["a"])
        assertEquals(listOf(3), cache["c"])
    }

    @Test fun replacingAndEvictingQueriesAccountsForEveryRow() {
        val cache = SearchResultCache<Int>(10, 4)
        cache["a"] = listOf(1, 2, 3)
        cache["b"] = listOf(4)
        cache["a"] = listOf(1)
        cache["c"] = listOf(2, 3)
        assertEquals(listOf(4), cache["b"])
        cache["large"] = listOf(5, 6, 7)
        assertNull(cache["a"])
        assertNull(cache["c"])
        assertEquals(listOf(4), cache["b"])
        cache["large"] = (1..5).toList()
        assertNull(cache["large"])
        cache["empty"] = emptyList()
        assertNull(cache["empty"])
        assertEquals(listOf(4), cache["b"])
    }
}

package com.omnislate.app.domain.deck

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard

// The SQL references each name twice. Stay below SQLite's 999 bind parameter limit.
private const val LOOKUP_BATCH_SIZE = 450

/** Preserve exact-name priority, then front-face matching and single-slash import aliases. */
internal suspend fun CardDao.resolveDeckNames(names: List<String>): Map<String, OracleCard?> {
    if (names.isEmpty()) return emptyMap()
    val keys = buildSet {
        for (name in names) {
            add(name)
            if ('/' in name) {
                val front = name.substringBefore('/').trim()
                if (front.isNotEmpty()) add(front)
            }
        }
    }
    val exact = mutableMapOf<String, OracleCard>()
    val faces = mutableMapOf<String, OracleCard>()
    for (batch in keys.chunked(LOOKUP_BATCH_SIZE)) {
        for (card in findCardsByNames(batch)) {
            val name = card.name.lowercase()
            exact.putIfAbsent(name, card)
            if (" // " in name) faces.putIfAbsent(name.substringBefore(" // "), card)
        }
    }

    fun lookup(key: String) = exact[key] ?: faces[key]
    return names.associateWith { name ->
        val key = name.lowercase()
        lookup(key) ?: if ('/' in key) lookup(key.substringBefore('/').trim()) else null
    }
}

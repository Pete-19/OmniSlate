package com.omnislate.app

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard

internal class FakeCardDao(initialCards: List<OracleCard>) : CardDao {
    private val cards = initialCards.toMutableList()

    override suspend fun upsertCards(cards: List<OracleCard>) {
        val ids = cards.map { it.oracleId }.toSet()
        this.cards.removeAll { it.oracleId in ids }
        this.cards.addAll(cards)
    }

    override suspend fun cardsByIds(ids: List<String>) = cards.filter { it.oracleId in ids }

    override fun observeCardsByName(names: List<String>) =
        kotlinx.coroutines.flow.flowOf(cards.filter { it.name in names })

    override suspend fun getCardCount(): Int = cards.size

    override suspend fun searchCardsFts(
        ftsQuery: String,
        rawQuery: String,
        limit: Int
    ): List<OracleCard> = searchCardsByNameOrType(rawQuery, limit)

    override suspend fun searchCardsByNameOrType(query: String, limit: Int): List<OracleCard> {
        return cards.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.typeLine.contains(query, ignoreCase = true)
        }.take(limit)
    }

    override suspend fun findCardByName(name: String): OracleCard? {
        return cards.firstOrNull {
            it.name.equals(name, ignoreCase = true) ||
                it.name.startsWith("$name // ", ignoreCase = true)
        }
    }

    override suspend fun findCardsByNames(names: List<String>): List<OracleCard> {
        val keys = names.map { it.lowercase() }.toSet()
        return cards.filter {
            it.name.lowercase() in keys || it.name.substringBefore(" // ").lowercase() in keys
        }
    }

    override suspend fun searchTokens(query: String, limit: Int): List<OracleCard> {
        return cards.filter { card ->
            val isToken = card.typeLine.contains("Token", ignoreCase = true) ||
                card.typeLine.contains("Emblem", ignoreCase = true)
            val matches = query.isBlank() ||
                card.name.contains(query, ignoreCase = true) ||
                card.typeLine.contains(query, ignoreCase = true) ||
                (card.oracleText?.contains(query, ignoreCase = true) == true)
            isToken && matches
        }.take(limit)
    }

    override suspend fun getCardByOracleId(oracleId: String): OracleCard? {
        return cards.firstOrNull { it.oracleId == oracleId }
    }

    override suspend fun searchCardsFiltered(
        query: androidx.sqlite.db.SupportSQLiteQuery
    ): List<OracleCard> = cards

    override suspend fun countCardsFiltered(
        query: androidx.sqlite.db.SupportSQLiteQuery
    ): Int = cards.size
}

package com.phaseshift.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    @Upsert
    suspend fun upsertCards(cards: List<OracleCard>)

    @Query("INSERT INTO oracle_cards_fts(oracle_cards_fts) VALUES('rebuild')")
    suspend fun rebuildFts()

    @Transaction
    suspend fun upsertBatch(cards: List<OracleCard>) {
        upsertCards(cards)
    }

    @Query("SELECT COUNT(*) FROM oracle_cards")
    fun observeCardCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM oracle_cards")
    suspend fun getCardCount(): Int

    /**
     * Instant offline FTS4 search across card name, typeLine, and oracleText,
     * ordering exact and prefix name matches first.
     */
    @Query(
        """
        SELECT oracle_cards.* FROM oracle_cards
        JOIN oracle_cards_fts ON oracle_cards.rowid = oracle_cards_fts.rowid
        WHERE oracle_cards_fts MATCH :ftsQuery
        ORDER BY
            CASE
                WHEN LOWER(oracle_cards.name) = LOWER(:rawQuery) THEN 0
                WHEN LOWER(oracle_cards.name) LIKE LOWER(:rawQuery) || '%' THEN 1
                ELSE 2
            END,
            oracle_cards.name ASC
        LIMIT :limit
        """
    )
    suspend fun searchCardsFts(
        ftsQuery: String,
        rawQuery: String,
        limit: Int = 50
    ): List<OracleCard>

    /**
     * Fallback substring search on name or typeLine when FTS syntax is bypassed.
     */
    @Query(
        """
        SELECT * FROM oracle_cards
        WHERE name LIKE '%' || :query || '%' COLLATE NOCASE
           OR typeLine LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY
            CASE
                WHEN LOWER(name) = LOWER(:query) THEN 0
                WHEN LOWER(name) LIKE LOWER(:query) || '%' THEN 1
                ELSE 2
            END,
            name ASC
        LIMIT :limit
        """
    )
    suspend fun searchCardsByNameOrType(query: String, limit: Int = 50): List<OracleCard>

    /**
     * Resolves a single card name (case-insensitive) or the front face of a double-faced/split card.
     */
    @Query(
        """
        SELECT * FROM oracle_cards
        WHERE LOWER(name) = LOWER(:name)
           OR LOWER(name) LIKE LOWER(:name) || ' // %'
        ORDER BY CASE WHEN LOWER(name) = LOWER(:name) THEN 0 ELSE 1 END
        LIMIT 1
        """
    )
    suspend fun findCardByName(name: String): OracleCard?

    @Query(
        """
        SELECT * FROM oracle_cards
        WHERE (typeLine LIKE '%Token%' COLLATE NOCASE OR typeLine LIKE '%Emblem%' COLLATE NOCASE)
          AND (
            :query = ''
            OR name LIKE '%' || :query || '%' COLLATE NOCASE
            OR typeLine LIKE '%' || :query || '%' COLLATE NOCASE
            OR oracleText LIKE '%' || :query || '%' COLLATE NOCASE
          )
        ORDER BY
            CASE
                WHEN :query != '' AND LOWER(name) = LOWER(:query) THEN 0
                WHEN :query != '' AND LOWER(name) LIKE LOWER(:query) || '%' THEN 1
                ELSE 2
            END,
            CASE WHEN imageUriNormal IS NOT NULL THEN 0 ELSE 1 END,
            name ASC
        LIMIT :limit
        """
    )
    suspend fun searchTokens(query: String, limit: Int = 80): List<OracleCard>

    @Query("SELECT * FROM oracle_cards WHERE oracleId = :oracleId LIMIT 1")
    suspend fun getCardByOracleId(oracleId: String): OracleCard?

    @androidx.room.RawQuery
    suspend fun searchCardsFiltered(query: androidx.sqlite.db.SupportSQLiteQuery): List<OracleCard>

    @androidx.room.RawQuery
    suspend fun countCardsFiltered(query: androidx.sqlite.db.SupportSQLiteQuery): Int
}

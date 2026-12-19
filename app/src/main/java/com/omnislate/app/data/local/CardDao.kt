package com.omnislate.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    @Upsert
    suspend fun upsertCards(cards: List<OracleCard>)

    @Query("SELECT * FROM oracle_cards WHERE oracleId IN (:ids)")
    suspend fun cardsByIds(ids: List<String>): List<OracleCard>

    // Exact names use the name index. Room emits only committed changes to the catalog.
    @Query("SELECT * FROM oracle_cards WHERE name IN (:names) ORDER BY oracleId")
    fun observeCardsByName(names: List<String>): Flow<List<OracleCard>>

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

    // Scan the narrow name index once per deck, then load the full rows for matching names.
    @Query(
        """
        SELECT * FROM oracle_cards WHERE name IN (
            SELECT name FROM oracle_cards
            WHERE name COLLATE NOCASE IN (:names)
               OR (instr(name, ' // ') > 0 AND
                   substr(name, 1, instr(name, ' // ') - 1) COLLATE NOCASE IN (:names))
        )
        ORDER BY rowid
        """
    )
    suspend fun findCardsByNames(names: List<String>): List<OracleCard>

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

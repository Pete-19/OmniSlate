package com.omnislate.app.ui

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.domain.deck.CardSearchFilter
import com.omnislate.app.domain.deck.OracleSqlQueryBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update

internal data class CatalogPage(
    val cards: List<OracleCard> = emptyList(),
    val total: Int = 0,
    val searching: Boolean = false
)

/** Run queries only while DB Search is visible. Keep one page across tab changes. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class CatalogSearch(scope: CoroutineScope, private val dao: CardDao) {
    private val filters = MutableStateFlow(CardSearchFilter())
    val filter = filters.asStateFlow()
    private val revision = MutableStateFlow(0)
    private data class Request(val filter: CardSearchFilter, val revision: Int)
    private var cached: Pair<Request, CatalogPage>? = null

    val page = combine(filters, revision, ::Request)
        .transformLatest { request ->
            val previous = cached
            if (request == previous?.first) {
                emit(previous.second)
                return@transformLatest
            }
            emit(previous?.second?.copy(searching = true) ?: CatalogPage(searching = true))
            if (!request.filter.isDefault && request.filter != previous?.first?.filter) delay(160L)
            val result = try {
                query(request.filter)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Leave failed queries uncached so the next visit retries.
                emit(CatalogPage())
                return@transformLatest
            }
            cached = request to result
            emit(result)
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(), CatalogPage(searching = true))

    fun updateFilter(transform: (CardSearchFilter) -> CardSearchFilter) = filters.update(transform)

    fun resetFilter() {
        filters.value = CardSearchFilter()
    }

    fun invalidate() {
        revision.update { it + 1 }
    }

    private suspend fun query(filter: CardSearchFilter): CatalogPage {
        // One extra row distinguishes an exact page from a truncated result.
        val rows = dao.searchCardsFiltered(
            OracleSqlQueryBuilder.buildFilteredSearchQuery(filter, limit = PAGE_SIZE + 1)
        )
        if (rows.size <= PAGE_SIZE) return CatalogPage(rows, rows.size)
        val count = dao.countCardsFiltered(OracleSqlQueryBuilder.buildFilteredCountQuery(filter))
        return CatalogPage(rows.take(PAGE_SIZE), count)
    }

    private companion object {
        const val PAGE_SIZE = 120
    }
}

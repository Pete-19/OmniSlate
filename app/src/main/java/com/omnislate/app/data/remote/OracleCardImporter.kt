package com.omnislate.app.data.remote

import androidx.room.withTransaction
import com.omnislate.app.data.local.ArenaDatabase
import com.omnislate.app.data.local.OracleCard
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** Apply a fully downloaded archive as one commit. A parse error or cancellation rolls it back. */
internal class OracleCardImporter(
    private val database: ArenaDatabase,
    private val json: Json
) {
    data class Result(val stored: Int, val changed: Int)

    suspend fun importArchive(
        input: InputStream,
        onProgress: suspend (Int) -> Unit
    ): Result = database.withTransaction {
        val dao = database.cardDao()
        val firstImport = dao.getCardCount() == 0
        val buffer = ArrayList<OracleCard>(BATCH_SIZE)
        var processed = 0
        var changed = 0

        suspend fun flush() {
            currentCoroutineContext().ensureActive()
            // Room's external-content FTS4 triggers index each upsert within this transaction.
            val updates = if (firstImport) buffer else {
                val existing = dao.cardsByIds(buffer.map { it.oracleId }).associateBy { it.oracleId }
                buffer.filter { existing[it.oracleId] != it }
            }
            if (updates.isNotEmpty()) dao.upsertCards(updates)
            changed += updates.size
            processed += buffer.size
            buffer.clear()
            onProgress(processed)
        }

        GZIPInputStream(input, 64 * 1024).bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (line.isBlank()) continue
                val entity = json.decodeFromString<ScryfallCardDto>(line).toEntity() ?: continue
                buffer.add(entity)
                if (buffer.size == BATCH_SIZE) flush()
            }
            if (buffer.isNotEmpty()) flush()
        }
        check(processed > 0) { "The downloaded catalog contained no usable cards." }
        currentCoroutineContext().ensureActive()
        Result(stored = dao.getCardCount(), changed = changed)
    }

    private companion object {
        const val BATCH_SIZE = 500
    }
}

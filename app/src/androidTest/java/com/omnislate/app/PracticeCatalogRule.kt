package com.omnislate.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.omnislate.app.data.local.ArenaDatabase
import com.omnislate.app.data.remote.OracleCardImporter
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** Exercise the production importer and Room invalidations without touching the installed catalog. */
class PracticeCatalogRule : ExternalResource() {
    private lateinit var db: ArenaDatabase
    private var previous: ArenaDatabase? = null

    private val records = listOf(
        """{"oracle_id":"1","name":"Plains","type_line":"Basic Land — Plains"}""",
        """{"oracle_id":"2","name":"Mountain","type_line":"Basic Land — Mountain"}""",
        """{"oracle_id":"3","name":"Wild Griffin","type_line":"Creature — Griffin","mana_cost":"{2}{W}","power":"2","toughness":"2","oracle_text":"Flying"}""",
        """{"oracle_id":"4","name":"Mana Tithe","type_line":"Instant","mana_cost":"{W}"}""",
        """{"oracle_id":"5","name":"Healing Salve","type_line":"Instant","mana_cost":"{W}"}""",
        """{"oracle_id":"6","name":"Shock","type_line":"Instant","mana_cost":"{R}"}"""
    )

    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, ArenaDatabase::class.java).build()
        importCards()
        previous = ArenaDatabase.replaceForTest(db)
    }

    fun clear() = db.clearAllTables()

    internal val database: ArenaDatabase get() = db

    fun importCards(limit: Int = records.size) {
        val archive = ByteArrayOutputStream()
        GZIPOutputStream(archive).bufferedWriter().use { it.write(records.take(limit).joinToString("\n")) }
        runBlocking {
            OracleCardImporter(db, ScryfallOracleSyncer.defaultJson)
                .importArchive(archive.toByteArray().inputStream()) {}
        }
    }

    override fun after() {
        ArenaDatabase.replaceForTest(previous)
        db.close()
    }
}

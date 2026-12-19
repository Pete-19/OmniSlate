package com.omnislate.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [OracleCard::class, OracleCardFts::class],
    version = 1,
    exportSchema = false
)
abstract class ArenaDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao

    companion object {
        @Volatile
        private var INSTANCE: ArenaDatabase? = null

        @androidx.annotation.VisibleForTesting
        internal fun replaceForTest(database: ArenaDatabase?): ArenaDatabase? = synchronized(this) {
            INSTANCE.also { INSTANCE = database }
        }

        fun getInstance(context: Context): ArenaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArenaDatabase::class.java,
                    "arena_tabletop.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

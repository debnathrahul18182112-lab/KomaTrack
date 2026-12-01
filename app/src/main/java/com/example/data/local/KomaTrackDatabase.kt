package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.DEFAULT_TAB_ID
import com.example.model.DEFAULT_TAB_NAME

@Database(
    entities = [MangaEntity::class, LibraryTabEntity::class],
    version = 2,
    exportSchema = false
)
abstract class KomaTrackDatabase : RoomDatabase() {
    abstract fun mangaDao(): MangaDao
    abstract fun libraryTabDao(): LibraryTabDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_tabs` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `library_tabs` (`id`, `name`, `description`, `createdAt`, `sortOrder`)
                    VALUES ('$DEFAULT_TAB_ID', '$DEFAULT_TAB_NAME', '', $now, 0)
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    ALTER TABLE `library_items`
                    ADD COLUMN `tabId` TEXT NOT NULL DEFAULT '$DEFAULT_TAB_ID'
                    """.trimIndent()
                )
            }
        }

        private val DEFAULT_TAB_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `library_tabs` (`id`, `name`, `description`, `createdAt`, `sortOrder`)
                    VALUES ('$DEFAULT_TAB_ID', '$DEFAULT_TAB_NAME', '', $now, 0)
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: KomaTrackDatabase? = null

        fun getInstance(context: Context): KomaTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KomaTrackDatabase::class.java,
                    "komatrack-library-db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(DEFAULT_TAB_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

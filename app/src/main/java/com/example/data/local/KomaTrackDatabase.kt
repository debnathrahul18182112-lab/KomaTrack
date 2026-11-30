package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MangaEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KomaTrackDatabase : RoomDatabase() {
    abstract fun mangaDao(): MangaDao

    companion object {
        @Volatile
        private var INSTANCE: KomaTrackDatabase? = null

        fun getInstance(context: Context): KomaTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KomaTrackDatabase::class.java,
                    "komatrack-library-db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

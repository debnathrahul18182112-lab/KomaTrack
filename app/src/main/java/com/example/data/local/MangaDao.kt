package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MangaDao {
    @Query("SELECT * FROM library_items ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MangaEntity>>

    @Query("SELECT * FROM library_items WHERE tabId = :tabId ORDER BY updatedAt DESC")
    fun observeByTab(tabId: String): Flow<List<MangaEntity>>

    @Query("SELECT * FROM library_items ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<MangaEntity>

    @Query("SELECT * FROM library_items WHERE tabId = :tabId ORDER BY updatedAt DESC")
    suspend fun getByTabOnce(tabId: String): List<MangaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MangaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MangaEntity>)

    @Query("DELETE FROM library_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM library_items WHERE tabId = :tabId")
    suspend fun deleteByTabId(tabId: String)

    @Query("UPDATE library_items SET tabId = :toTabId WHERE tabId = :fromTabId")
    suspend fun moveItemsToTab(fromTabId: String, toTabId: String)

    @Query("DELETE FROM library_items")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<MangaEntity>) {
        clearAll()
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }

    @Transaction
    suspend fun replaceItemsForTab(tabId: String, items: List<MangaEntity>) {
        deleteByTabId(tabId)
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }
}

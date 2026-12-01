package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryTabDao {
    @Query("SELECT * FROM library_tabs ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllTabs(): Flow<List<LibraryTabEntity>>

    @Query("SELECT * FROM library_tabs ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllTabsOnce(): List<LibraryTabEntity>

    @Query("SELECT * FROM library_tabs WHERE id = :id LIMIT 1")
    suspend fun getTabById(id: String): LibraryTabEntity?

    @Query("SELECT MAX(sortOrder) FROM library_tabs")
    suspend fun getMaxSortOrder(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: LibraryTabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllTabs(tabs: List<LibraryTabEntity>)

    @Query("UPDATE library_tabs SET name = :name, description = :description WHERE id = :id")
    suspend fun updateTabDetails(id: String, name: String, description: String)

    @Query("DELETE FROM library_tabs WHERE id = :id")
    suspend fun deleteTabById(id: String)

    @Query("DELETE FROM library_tabs")
    suspend fun clearAllTabs()

    @Transaction
    suspend fun replaceAllTabs(tabs: List<LibraryTabEntity>) {
        clearAllTabs()
        if (tabs.isNotEmpty()) {
            upsertAllTabs(tabs)
        }
    }
}

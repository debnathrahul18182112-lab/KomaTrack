package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.DEFAULT_TAB_ID
import com.example.model.DEFAULT_TAB_NAME

@Entity(tableName = "library_tabs")
data class LibraryTabEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
) {
    companion object {
        fun defaultMain(createdAt: Long = System.currentTimeMillis()): LibraryTabEntity =
            LibraryTabEntity(
                id = DEFAULT_TAB_ID,
                name = DEFAULT_TAB_NAME,
                description = "",
                createdAt = createdAt,
                sortOrder = 0
            )
    }
}

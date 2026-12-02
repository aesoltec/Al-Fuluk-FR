package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationHistoryDao {
    @Query("SELECT * FROM translation_history ORDER BY createdAt DESC")
    fun observeAllHistory(): Flow<List<TranslationHistoryEntryEntity>>

    @Query("SELECT * FROM translation_history WHERE documentId = :documentId ORDER BY createdAt DESC")
    fun observeHistoryForDocument(documentId: String): Flow<List<TranslationHistoryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntry(entry: TranslationHistoryEntryEntity): Long

    @Query("DELETE FROM translation_history WHERE id = :id")
    suspend fun deleteHistoryEntryById(id: Long)

    @Query("DELETE FROM translation_history")
    suspend fun clearAllHistory()
}

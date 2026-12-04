package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArabicPageTextDao {
    @Query("SELECT * FROM arabic_page_texts WHERE documentId = :documentId AND pageNumber = :pageNumber LIMIT 1")
    suspend fun getArabicText(documentId: String, pageNumber: Int): ArabicPageTextEntity?

    @Query("SELECT * FROM arabic_page_texts WHERE documentId = :documentId")
    fun observeForDocument(documentId: String): Flow<List<ArabicPageTextEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArabicText(entity: ArabicPageTextEntity)
}

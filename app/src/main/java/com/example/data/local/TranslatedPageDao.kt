package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslatedPageDao {
    @Query("SELECT * FROM translated_pages WHERE documentId = :documentId ORDER BY pageNumber ASC")
    fun observePagesForDocument(documentId: String): Flow<List<TranslatedPageEntity>>

    @Query("SELECT * FROM translated_pages WHERE isFavorite = 1 ORDER BY favoritedAt DESC")
    fun observeAllFavorites(): Flow<List<TranslatedPageEntity>>

    @Query("SELECT * FROM translated_pages WHERE documentId = :documentId AND pageNumber = :pageNumber LIMIT 1")
    suspend fun getPage(documentId: String, pageNumber: Int): TranslatedPageEntity?

    @Query("SELECT * FROM translated_pages WHERE documentId = :documentId AND pageNumber IN (:pages) ORDER BY pageNumber ASC")
    suspend fun getPagesInList(documentId: String, pages: List<Int>): List<TranslatedPageEntity>

    @Query("SELECT * FROM translated_pages WHERE documentId = :documentId")
    suspend fun getAllForDocument(documentId: String): List<TranslatedPageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPage(page: TranslatedPageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPages(pages: List<TranslatedPageEntity>)

    @Query(
        "UPDATE translated_pages SET isFavorite = :isFavorite, favoritedAt = :favoritedAt WHERE documentId = :documentId AND pageNumber = :pageNumber"
    )
    suspend fun updateFavorite(
        documentId: String,
        pageNumber: Int,
        isFavorite: Boolean,
        favoritedAt: Long?
    )

    @Query("DELETE FROM translated_pages WHERE documentId = :documentId AND pageNumber = :pageNumber")
    suspend fun deletePage(documentId: String, pageNumber: Int)

    @Query("DELETE FROM translated_pages WHERE documentId = :documentId")
    suspend fun deleteAllForDocument(documentId: String)
}

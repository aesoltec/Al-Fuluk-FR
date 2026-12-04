package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE documentId = :documentId ORDER BY createdAt DESC")
    fun observeBookmarksForDocument(documentId: String): Flow<List<BookmarkEntity>>

    @Query(
        "SELECT * FROM bookmarks WHERE documentId = :documentId AND type = 'CHAPTER' AND chapterId = :chapterId LIMIT 1"
    )
    suspend fun getChapterBookmark(documentId: String, chapterId: String): BookmarkEntity?

    @Query(
        "SELECT * FROM bookmarks WHERE documentId = :documentId AND type = 'PASSAGE' AND pageNumber = :pageNumber ORDER BY createdAt DESC"
    )
    suspend fun getPassageBookmarksForPage(documentId: String, pageNumber: Int): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)

    @Query(
        "DELETE FROM bookmarks WHERE documentId = :documentId AND type = 'PASSAGE' AND pageNumber = :pageNumber"
    )
    suspend fun deletePassageBookmarksForPage(documentId: String, pageNumber: Int)

    @Query(
        "DELETE FROM bookmarks WHERE documentId = :documentId AND type = 'CHAPTER' AND chapterId = :chapterId"
    )
    suspend fun deleteChapterBookmark(documentId: String, chapterId: String)
}

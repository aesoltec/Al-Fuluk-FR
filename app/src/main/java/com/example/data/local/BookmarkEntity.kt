package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class BookmarkType {
    PASSAGE,
    CHAPTER
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: String,
    val documentTitle: String,
    val documentFilePath: String = "",
    val isBundledTreatise: Boolean = true,
    val type: String = BookmarkType.PASSAGE.name,
    val pageNumber: Int,
    val endPageNumber: Int? = null,
    val chapterId: String? = null,
    val title: String,
    val excerpt: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val bookmarkType: BookmarkType
        get() = if (type == BookmarkType.CHAPTER.name) BookmarkType.CHAPTER else BookmarkType.PASSAGE
}

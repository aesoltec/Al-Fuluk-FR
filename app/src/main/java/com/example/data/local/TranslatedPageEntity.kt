package com.example.data.local

import androidx.room.Entity

@Entity(
    tableName = "translated_pages",
    primaryKeys = ["documentId", "pageNumber"]
)
data class TranslatedPageEntity(
    val documentId: String,
    val documentTitle: String,
    val documentFilePath: String = "",
    val isBundledTreatise: Boolean = true,
    val pageNumber: Int,
    val frenchTitle: String,
    val frenchMarkdown: String,
    val summaryFr: String,
    val isFavorite: Boolean = false,
    val favoritedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

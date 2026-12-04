package com.example.data.local

import androidx.room.Entity

@Entity(
    tableName = "arabic_page_texts",
    primaryKeys = ["documentId", "pageNumber"]
)
data class ArabicPageTextEntity(
    val documentId: String,
    val pageNumber: Int,
    val arabicText: String,
    val updatedAt: Long = System.currentTimeMillis()
)

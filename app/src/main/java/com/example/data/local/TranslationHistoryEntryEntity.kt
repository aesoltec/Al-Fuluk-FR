package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "translation_history")
data class TranslationHistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: String,
    val documentTitle: String,
    val documentFilePath: String,
    val isBundledTreatise: Boolean,
    val pageNumber: Int,
    val frenchTitle: String,
    val frenchMarkdown: String,
    val summaryFr: String,
    val isBatchTranslation: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

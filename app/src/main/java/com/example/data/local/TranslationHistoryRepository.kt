package com.example.data.local

import com.example.data.model.ActiveDocument
import kotlinx.coroutines.flow.Flow

class TranslationHistoryRepository(
    private val pageDao: TranslatedPageDao,
    private val historyDao: TranslationHistoryDao
) {
    val allHistory: Flow<List<TranslationHistoryEntryEntity>> = historyDao.observeAllHistory()
    val allFavorites: Flow<List<TranslatedPageEntity>> = pageDao.observeAllFavorites()

    fun observePagesForDocument(documentId: String): Flow<List<TranslatedPageEntity>> =
        pageDao.observePagesForDocument(documentId)

    suspend fun getCachedPage(documentId: String, pageNumber: Int): TranslatedPageEntity? =
        pageDao.getPage(documentId, pageNumber)

    suspend fun saveTranslation(
        document: ActiveDocument,
        pageNumber: Int,
        frenchTitle: String,
        frenchMarkdown: String,
        summaryFr: String,
        isBatchTranslation: Boolean
    ) {
        val now = System.currentTimeMillis()
        val existing = pageDao.getPage(document.id, pageNumber)
        pageDao.upsertPage(
            TranslatedPageEntity(
                documentId = document.id,
                documentTitle = document.title,
                documentFilePath = document.localFilePath,
                isBundledTreatise = document.isBundledTreatise,
                pageNumber = pageNumber,
                frenchTitle = frenchTitle,
                frenchMarkdown = frenchMarkdown,
                summaryFr = summaryFr,
                isFavorite = existing?.isFavorite ?: false,
                favoritedAt = existing?.favoritedAt,
                updatedAt = now
            )
        )
        historyDao.insertHistoryEntry(
            TranslationHistoryEntryEntity(
                documentId = document.id,
                documentTitle = document.title,
                documentFilePath = document.localFilePath,
                isBundledTreatise = document.isBundledTreatise,
                pageNumber = pageNumber,
                frenchTitle = frenchTitle,
                frenchMarkdown = frenchMarkdown,
                summaryFr = summaryFr,
                isBatchTranslation = isBatchTranslation,
                createdAt = now
            )
        )
    }

    suspend fun setFavorite(documentId: String, pageNumber: Int, isFavorite: Boolean) {
        val timestamp = if (isFavorite) System.currentTimeMillis() else null
        pageDao.updateFavorite(documentId, pageNumber, isFavorite, timestamp)
    }

    suspend fun saveHistoryEntryAsFavorite(entry: TranslationHistoryEntryEntity) {
        val existing = pageDao.getPage(entry.documentId, entry.pageNumber)
        val now = System.currentTimeMillis()
        if (existing != null) {
            pageDao.updateFavorite(entry.documentId, entry.pageNumber, true, now)
        } else {
            pageDao.upsertPage(
                TranslatedPageEntity(
                    documentId = entry.documentId,
                    documentTitle = entry.documentTitle,
                    documentFilePath = entry.documentFilePath,
                    isBundledTreatise = entry.isBundledTreatise,
                    pageNumber = entry.pageNumber,
                    frenchTitle = entry.frenchTitle,
                    frenchMarkdown = entry.frenchMarkdown,
                    summaryFr = entry.summaryFr,
                    isFavorite = true,
                    favoritedAt = now,
                    updatedAt = entry.createdAt
                )
            )
        }
    }

    suspend fun deleteCachedPage(documentId: String, pageNumber: Int) {
        pageDao.deletePage(documentId, pageNumber)
    }

    suspend fun deleteHistoryEntry(id: Long) {
        historyDao.deleteHistoryEntryById(id)
    }

    suspend fun clearAllHistory() {
        historyDao.clearAllHistory()
    }
}

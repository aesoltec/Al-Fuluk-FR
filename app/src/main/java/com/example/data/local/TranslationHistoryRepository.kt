package com.example.data.local

import com.example.data.model.ActiveDocument
import com.example.data.model.BookSection
import com.example.data.model.TreatiseCatalog
import kotlinx.coroutines.flow.Flow

class TranslationHistoryRepository(
    private val pageDao: TranslatedPageDao,
    private val historyDao: TranslationHistoryDao,
    private val bookmarkDao: BookmarkDao? = null,
    private val arabicPageTextDao: ArabicPageTextDao? = null
) {
    val allHistory: Flow<List<TranslationHistoryEntryEntity>> = historyDao.observeAllHistory()
    val allFavorites: Flow<List<TranslatedPageEntity>> = pageDao.observeAllFavorites()
    val allBookmarks: Flow<List<BookmarkEntity>>? = bookmarkDao?.observeAllBookmarks()

    fun observePagesForDocument(documentId: String): Flow<List<TranslatedPageEntity>> =
        pageDao.observePagesForDocument(documentId)

    fun observeArabicTextsForDocument(documentId: String): Flow<List<ArabicPageTextEntity>>? =
        arabicPageTextDao?.observeForDocument(documentId)

    suspend fun getCachedArabicText(documentId: String, pageNumber: Int): String? =
        arabicPageTextDao?.getArabicText(documentId, pageNumber)?.arabicText?.takeIf { it.isNotBlank() }

    suspend fun saveArabicText(documentId: String, pageNumber: Int, arabicText: String) {
        val cleaned = arabicText.trim()
        if (cleaned.isEmpty()) return
        arabicPageTextDao?.upsertArabicText(
            ArabicPageTextEntity(
                documentId = documentId,
                pageNumber = pageNumber,
                arabicText = cleaned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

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

    suspend fun seedVerifiedBundledPages(
        document: ActiveDocument,
        verifiedPages: List<VerifiedTreatisePage>
    ) {
        if (verifiedPages.isEmpty()) return
        val now = System.currentTimeMillis()
        val existingByPage = pageDao.getAllForDocument(document.id).associateBy { it.pageNumber }
        val entities = verifiedPages.map { verified ->
            val existing = existingByPage[verified.pageNumber]
            TranslatedPageEntity(
                documentId = document.id,
                documentTitle = document.title,
                documentFilePath = document.localFilePath,
                isBundledTreatise = document.isBundledTreatise,
                pageNumber = verified.pageNumber,
                frenchTitle = verified.title,
                frenchMarkdown = verified.markdown,
                summaryFr = verified.summary,
                isFavorite = existing?.isFavorite ?: false,
                favoritedAt = existing?.favoritedAt,
                updatedAt = now
            )
        }
        pageDao.upsertPages(entities)
    }

    suspend fun setFavorite(documentId: String, pageNumber: Int, isFavorite: Boolean) {
        val timestamp = if (isFavorite) System.currentTimeMillis() else null
        pageDao.updateFavorite(documentId, pageNumber, isFavorite, timestamp)
        val dao = bookmarkDao ?: return
        if (isFavorite) {
            val existing = dao.getPassageBookmarksForPage(documentId, pageNumber)
            if (existing.isEmpty()) {
                val page = pageDao.getPage(documentId, pageNumber)
                if (page != null) {
                    val section = if (page.isBundledTreatise) {
                        TreatiseCatalog.findSectionForPage(pageNumber)
                    } else null
                    dao.insertBookmark(
                        BookmarkEntity(
                            documentId = page.documentId,
                            documentTitle = page.documentTitle,
                            documentFilePath = page.documentFilePath,
                            isBundledTreatise = page.isBundledTreatise,
                            type = BookmarkType.PASSAGE.name,
                            pageNumber = page.pageNumber,
                            chapterId = section?.id,
                            title = page.frenchTitle.ifBlank { "Page ${page.pageNumber}" },
                            excerpt = page.summaryFr,
                            note = "",
                            createdAt = timestamp ?: System.currentTimeMillis()
                        )
                    )
                }
            }
        } else {
            dao.deletePassageBookmarksForPage(documentId, pageNumber)
        }
    }

    suspend fun addPassageBookmark(
        document: ActiveDocument,
        pageNumber: Int,
        title: String,
        excerpt: String,
        note: String
    ) {
        val dao = bookmarkDao ?: return
        val now = System.currentTimeMillis()
        val section = if (document.isBundledTreatise) {
            TreatiseCatalog.findSectionForPage(pageNumber)
        } else null
        dao.insertBookmark(
            BookmarkEntity(
                documentId = document.id,
                documentTitle = document.title,
                documentFilePath = document.localFilePath,
                isBundledTreatise = document.isBundledTreatise,
                type = BookmarkType.PASSAGE.name,
                pageNumber = pageNumber,
                chapterId = section?.id,
                title = title.trim().ifBlank { "Passage — Page $pageNumber" },
                excerpt = excerpt.trim(),
                note = note.trim(),
                createdAt = now
            )
        )
        val cached = pageDao.getPage(document.id, pageNumber)
        if (cached != null && !cached.isFavorite) {
            pageDao.updateFavorite(document.id, pageNumber, true, now)
        }
    }

    suspend fun toggleChapterBookmark(
        document: ActiveDocument,
        section: BookSection,
        note: String = ""
    ): Boolean {
        val dao = bookmarkDao ?: return false
        val existing = dao.getChapterBookmark(document.id, section.id)
        return if (existing != null) {
            dao.deleteBookmarkById(existing.id)
            false
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    documentId = document.id,
                    documentTitle = document.title,
                    documentFilePath = document.localFilePath,
                    isBundledTreatise = document.isBundledTreatise,
                    type = BookmarkType.CHAPTER.name,
                    pageNumber = section.startPdfPage,
                    endPageNumber = section.endPdfPage,
                    chapterId = section.id,
                    title = section.titleFr,
                    excerpt = "${section.arabicTitle} — ${section.descriptionFr}",
                    note = note.trim(),
                    createdAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun addChapterBookmark(
        document: ActiveDocument,
        section: BookSection,
        note: String
    ) {
        val dao = bookmarkDao ?: return
        val existing = dao.getChapterBookmark(document.id, section.id)
        existing?.let { dao.deleteBookmarkById(it.id) }
        dao.insertBookmark(
            BookmarkEntity(
                documentId = document.id,
                documentTitle = document.title,
                documentFilePath = document.localFilePath,
                isBundledTreatise = document.isBundledTreatise,
                type = BookmarkType.CHAPTER.name,
                pageNumber = section.startPdfPage,
                endPageNumber = section.endPdfPage,
                chapterId = section.id,
                title = section.titleFr,
                excerpt = "${section.arabicTitle} — ${section.descriptionFr}",
                note = note.trim(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteBookmark(bookmark: BookmarkEntity) {
        val dao = bookmarkDao ?: return
        dao.deleteBookmarkById(bookmark.id)
        if (bookmark.bookmarkType == BookmarkType.PASSAGE) {
            val remaining = dao.getPassageBookmarksForPage(bookmark.documentId, bookmark.pageNumber)
            if (remaining.isEmpty()) {
                pageDao.updateFavorite(bookmark.documentId, bookmark.pageNumber, false, null)
            }
        }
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
        val dao = bookmarkDao ?: return
        if (dao.getPassageBookmarksForPage(entry.documentId, entry.pageNumber).isEmpty()) {
            val section = if (entry.isBundledTreatise) {
                TreatiseCatalog.findSectionForPage(entry.pageNumber)
            } else null
            dao.insertBookmark(
                BookmarkEntity(
                    documentId = entry.documentId,
                    documentTitle = entry.documentTitle,
                    documentFilePath = entry.documentFilePath,
                    isBundledTreatise = entry.isBundledTreatise,
                    type = BookmarkType.PASSAGE.name,
                    pageNumber = entry.pageNumber,
                    chapterId = section?.id,
                    title = entry.frenchTitle.ifBlank { "Page ${entry.pageNumber}" },
                    excerpt = entry.summaryFr,
                    note = "",
                    createdAt = now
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

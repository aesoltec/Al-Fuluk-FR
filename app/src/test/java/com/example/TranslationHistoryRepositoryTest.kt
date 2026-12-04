package com.example

import com.example.data.local.TranslatedPageDao
import com.example.data.local.TranslatedPageEntity
import com.example.data.local.TranslationHistoryDao
import com.example.data.local.TranslationHistoryEntryEntity
import com.example.data.local.TranslationHistoryRepository
import com.example.data.model.ActiveDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationHistoryRepositoryTest {

    private class FakeTranslatedPageDao : TranslatedPageDao {
        private val items = MutableStateFlow<List<TranslatedPageEntity>>(emptyList())

        override fun observePagesForDocument(documentId: String): Flow<List<TranslatedPageEntity>> =
            items.map { list -> list.filter { it.documentId == documentId }.sortedBy { it.pageNumber } }

        override fun observeAllFavorites(): Flow<List<TranslatedPageEntity>> =
            items.map { list ->
                list.filter { it.isFavorite }.sortedByDescending { it.favoritedAt ?: 0L }
            }

        override suspend fun getPage(documentId: String, pageNumber: Int): TranslatedPageEntity? =
            items.value.firstOrNull { it.documentId == documentId && it.pageNumber == pageNumber }

        override suspend fun getPagesInList(documentId: String, pages: List<Int>): List<TranslatedPageEntity> =
            items.value.filter { it.documentId == documentId && it.pageNumber in pages }.sortedBy { it.pageNumber }

        override suspend fun getAllForDocument(documentId: String): List<TranslatedPageEntity> =
            items.value.filter { it.documentId == documentId }

        override suspend fun upsertPage(page: TranslatedPageEntity) {
            items.value = items.value.filterNot {
                it.documentId == page.documentId && it.pageNumber == page.pageNumber
            } + page
        }

        override suspend fun upsertPages(pages: List<TranslatedPageEntity>) {
            val keys = pages.map { it.documentId to it.pageNumber }.toSet()
            items.value = items.value.filterNot {
                (it.documentId to it.pageNumber) in keys
            } + pages
        }

        override suspend fun updateFavorite(
            documentId: String,
            pageNumber: Int,
            isFavorite: Boolean,
            favoritedAt: Long?
        ) {
            items.value = items.value.map { page ->
                if (page.documentId == documentId && page.pageNumber == pageNumber) {
                    page.copy(isFavorite = isFavorite, favoritedAt = favoritedAt)
                } else {
                    page
                }
            }
        }

        override suspend fun deletePage(documentId: String, pageNumber: Int) {
            items.value = items.value.filterNot {
                it.documentId == documentId && it.pageNumber == pageNumber
            }
        }

        override suspend fun deleteAllForDocument(documentId: String) {
            items.value = items.value.filterNot { it.documentId == documentId }
        }
    }

    private class FakeTranslationHistoryDao : TranslationHistoryDao {
        private val items = MutableStateFlow<List<TranslationHistoryEntryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllHistory(): Flow<List<TranslationHistoryEntryEntity>> =
            items.map { it.sortedByDescending { entry -> entry.createdAt } }

        override fun observeHistoryForDocument(documentId: String): Flow<List<TranslationHistoryEntryEntity>> =
            items.map { list -> list.filter { it.documentId == documentId }.sortedByDescending { it.createdAt } }

        override suspend fun insertHistoryEntry(entry: TranslationHistoryEntryEntity): Long {
            val id = if (entry.id == 0L) nextId++ else entry.id
            items.value = items.value + entry.copy(id = id)
            return id
        }

        override suspend fun deleteHistoryEntryById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun clearAllHistory() {
            items.value = emptyList()
        }
    }

    @Test
    fun `saving translation persists cache, history, and preserves favorite status`() = runTest {
        val repo = TranslationHistoryRepository(FakeTranslatedPageDao(), FakeTranslationHistoryDao())
        val doc = ActiveDocument(
            id = "al_fuluk_mashhun",
            title = "L’Arche chargée",
            subtitle = "Traité",
            localFilePath = "/tmp/al_fuluk.pdf",
            pageCount = 407,
            isBundledTreatise = true
        )

        repo.saveTranslation(
            document = doc,
            pageNumber = 17,
            frenchTitle = "Introduction de l’auteur",
            frenchMarkdown = "# Introduction\n\nTexte traduit.",
            summaryFr = "Texte traduit.",
            isBatchTranslation = false
        )

        val cached = repo.getCachedPage(doc.id, 17)
        assertNotNull(cached)
        assertFalse(cached!!.isFavorite)

        // Toggle favorite ON
        repo.setFavorite(doc.id, 17, true)
        assertEquals(1, repo.allFavorites.first().size)
        assertTrue(repo.getCachedPage(doc.id, 17)!!.isFavorite)

        // Re-translate should preserve favorite status
        repo.saveTranslation(
            document = doc,
            pageNumber = 17,
            frenchTitle = "Introduction révisée",
            frenchMarkdown = "# Introduction\n\nTexte révisé.",
            summaryFr = "Texte révisé.",
            isBatchTranslation = false
        )
        assertTrue(repo.getCachedPage(doc.id, 17)!!.isFavorite)
        assertEquals(2, repo.allHistory.first().size)

        // Delete cached page and restore as offline favorite from history
        repo.deleteCachedPage(doc.id, 17)
        assertNull(repo.getCachedPage(doc.id, 17))
        assertEquals(0, repo.allFavorites.first().size)

        repo.saveHistoryEntryAsFavorite(repo.allHistory.first().first())
        assertEquals(1, repo.allFavorites.first().size)
        assertTrue(repo.getCachedPage(doc.id, 17)!!.isFavorite)
    }

    @Test
    fun `seeding verified bundled pages preserves favorites without polluting history`() = runTest {
        val repo = TranslationHistoryRepository(FakeTranslatedPageDao(), FakeTranslationHistoryDao())
        val doc = ActiveDocument(
            id = "al_fuluk_al_mashhun",
            title = "L’Arche chargée",
            subtitle = "Traité",
            localFilePath = "/tmp/al_fuluk.pdf",
            pageCount = 407,
            isBundledTreatise = true
        )

        repo.saveTranslation(
            document = doc,
            pageNumber = 380,
            frenchTitle = "Ancienne page",
            frenchMarkdown = "# Ancienne\n\nTexte.",
            summaryFr = "Ancien résumé.",
            isBatchTranslation = false
        )
        repo.setFavorite(doc.id, 380, true)

        repo.seedVerifiedBundledPages(
            document = doc,
            verifiedPages = listOf(
                com.example.data.local.VerifiedTreatisePage(
                    pageNumber = 372,
                    title = "Jadwal al-Jadāwil",
                    summary = "Matrice 16x16",
                    markdown = "# Jadwal al-Jadāwil\n\nContenu vérifié."
                ),
                com.example.data.local.VerifiedTreatisePage(
                    pageNumber = 380,
                    title = "Table de la lettre Khā’ (خ)",
                    summary = "Table rétablie",
                    markdown = "# Khā’\n\nTexte vérifié."
                )
            )
        )

        val p380 = repo.getCachedPage(doc.id, 380)
        assertNotNull(p380)
        assertEquals("Table de la lettre Khā’ (خ)", p380!!.frenchTitle)
        assertTrue(p380.isFavorite)
        assertNotNull(p380.favoritedAt)
        assertNotNull(repo.getCachedPage(doc.id, 372))
        // History should still contain only the single manual saveTranslation call
        assertEquals(1, repo.allHistory.first().size)
    }
}

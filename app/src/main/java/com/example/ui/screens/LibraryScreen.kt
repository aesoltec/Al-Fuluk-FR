package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.BookmarkType
import com.example.data.local.TranslatedPageEntity
import com.example.data.local.TranslationHistoryEntryEntity
import com.example.data.model.ActiveDocument
import com.example.data.model.BookSection
import com.example.data.model.TreatiseCatalog
import com.example.ui.components.BookmarkItemCard
import com.example.ui.components.FormattedFrenchContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LibrarySubTab {
    CHAPTERS,
    TRANSLATED_PAGES,
    FAVORITES,
    HISTORY
}

private enum class LibraryBookmarkFilter {
    ALL,
    PASSAGES,
    CHAPTERS
}

@Composable
fun LibraryScreen(
    activeDocument: ActiveDocument?,
    translatedPages: List<TranslatedPageEntity>,
    favoritePages: List<TranslatedPageEntity>,
    bookmarks: List<BookmarkEntity> = emptyList(),
    translationHistory: List<TranslationHistoryEntryEntity>,
    onOpenPage: (Int) -> Unit,
    onTranslateSectionStart: (BookSection) -> Unit,
    onDeleteTranslatedPage: (Int) -> Unit,
    onExportSinglePage: (TranslatedPageEntity) -> Unit,
    onToggleFavorite: (TranslatedPageEntity) -> Unit,
    onOpenFavorite: (TranslatedPageEntity, onOfflineFallback: (TranslatedPageEntity) -> Unit) -> Unit,
    onToggleChapterBookmark: (BookSection) -> Unit = {},
    onOpenBookmark: (BookmarkEntity) -> Unit = {},
    onDeleteBookmark: (BookmarkEntity) -> Unit = {},
    onBookmarkHistoryEntry: (TranslationHistoryEntryEntity) -> Unit,
    onOpenHistoryEntry: (TranslationHistoryEntryEntity) -> Unit,
    onExportHistoryEntry: (TranslationHistoryEntryEntity) -> Unit,
    onDeleteHistoryEntry: (Long) -> Unit,
    onClearAllHistory: () -> Unit,
    onOpenExternalPdf: () -> Unit,
    onRestoreBundledTreatise: () -> Unit,
    fontScale: Float = 1.0f,
    searchQuery: String = "",
    selectedChapterFilterId: String? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onClearChapterFilter: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isBundled = activeDocument?.isBundledTreatise == true
    val availableTabs = remember(isBundled) {
        if (isBundled) {
            listOf(
                LibrarySubTab.CHAPTERS,
                LibrarySubTab.TRANSLATED_PAGES,
                LibrarySubTab.FAVORITES,
                LibrarySubTab.HISTORY
            )
        } else {
            listOf(
                LibrarySubTab.TRANSLATED_PAGES,
                LibrarySubTab.FAVORITES,
                LibrarySubTab.HISTORY
            )
        }
    }
    var selectedIndex by remember(isBundled) { mutableIntStateOf(0) }
    val activeSubTab = availableTabs.getOrElse(selectedIndex) { availableTabs.first() }
    var localSearchQuery by remember { mutableStateOf("") }
    val effectiveQuery = if (onSearchQueryChange != null) searchQuery else localSearchQuery
    val updateQuery: (String) -> Unit = { q ->
        if (onSearchQueryChange != null) onSearchQueryChange(q) else localSearchQuery = q
    }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var offlinePreviewFavorite by remember { mutableStateOf<TranslatedPageEntity?>(null) }

    val activeChapterFilter = remember(selectedChapterFilterId, isBundled) {
        if (isBundled && selectedChapterFilterId != null) {
            TreatiseCatalog.sections.firstOrNull { it.id == selectedChapterFilterId }
        } else {
            null
        }
    }

    val translatedPageSet = remember(translatedPages) {
        translatedPages.map { it.pageNumber }.toSet()
    }
    val favoriteKeySet = remember(favoritePages) {
        favoritePages.map { it.documentId to it.pageNumber }.toSet()
    }
    val bookmarkedChapterIds = remember(bookmarks, activeDocument?.id) {
        bookmarks
            .filter { it.documentId == activeDocument?.id && it.bookmarkType == BookmarkType.CHAPTER }
            .mapNotNull { it.chapterId }
            .toSet()
    }
    val unmirroredFavorites = remember(favoritePages, bookmarks) {
        val passageKeys = bookmarks
            .filter { it.bookmarkType == BookmarkType.PASSAGE }
            .map { it.documentId to it.pageNumber }
            .toSet()
        favoritePages.filter { (it.documentId to it.pageNumber) !in passageKeys }
    }
    val totalBookmarksCount = bookmarks.size + unmirroredFavorites.size
    var bookmarkFilter by remember { mutableStateOf(LibraryBookmarkFilter.ALL) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active document summary card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = activeDocument?.title ?: stringResource(R.string.default_book_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${translatedPages.size} page(s) traduite(s) • $totalBookmarksCount signet(s) • ${translationHistory.size} historique",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenExternalPdf,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("library_open_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_open_pdf))
                    }
                    if (!isBundled) {
                        FilledTonalButton(
                            onClick = onRestoreBundledTreatise,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("restore_treatise_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Revenir à Al-Fuluk")
                        }
                    }
                }
            }
        }

        // Search box
        OutlinedTextField(
            value = effectiveQuery,
            onValueChange = updateQuery,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = null)
            },
            trailingIcon = {
                if (effectiveQuery.isNotEmpty() || activeChapterFilter != null) {
                    IconButton(
                        onClick = {
                            updateQuery("")
                            onClearChapterFilter?.invoke()
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Effacer")
                    }
                }
            },
            supportingText = activeChapterFilter?.let { sec ->
                { Text("Filtre chapitre actif : ${sec.titleFr}") }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("library_search_input")
        )

        ScrollableTabRow(
            selectedTabIndex = selectedIndex.coerceIn(0, (availableTabs.size - 1).coerceAtLeast(0)),
            edgePadding = 0.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            divider = {}
        ) {
            availableTabs.forEachIndexed { index, subTab ->
                val label = when (subTab) {
                    LibrarySubTab.CHAPTERS -> stringResource(R.string.tab_chapters)
                    LibrarySubTab.TRANSLATED_PAGES -> "Pages (${translatedPages.size})"
                    LibrarySubTab.FAVORITES -> "${stringResource(R.string.tab_favorites)} ($totalBookmarksCount)"
                    LibrarySubTab.HISTORY -> "${stringResource(R.string.tab_history)} (${translationHistory.size})"
                }
                Tab(
                    selected = selectedIndex == index,
                    onClick = { selectedIndex = index },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("subtab_${subTab.name.lowercase()}")
                )
            }
        }

        when (activeSubTab) {
            LibrarySubTab.CHAPTERS -> {
                val filteredSections = remember(effectiveQuery, activeChapterFilter) {
                    val q = effectiveQuery.trim().lowercase()
                    TreatiseCatalog.sections.filter { sec ->
                        val matchesChap = activeChapterFilter == null || sec.id == activeChapterFilter.id
                        val matchesText = q.isEmpty() ||
                            sec.titleFr.lowercase().contains(q) ||
                            sec.arabicTitle.lowercase().contains(q) ||
                            sec.descriptionFr.lowercase().contains(q)
                        matchesChap && matchesText
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredSections, key = { it.id }) { section ->
                        val sectionCount = (section.endPdfPage - section.startPdfPage) + 1
                        val translatedInSection = (section.startPdfPage..section.endPdfPage)
                            .count { it in translatedPageSet }

                        SectionCard(
                            section = section,
                            translatedCount = translatedInSection,
                            totalCount = sectionCount,
                            isBookmarked = section.id in bookmarkedChapterIds,
                            onToggleBookmark = { onToggleChapterBookmark(section) },
                            onRead = { onOpenPage(section.startPdfPage) },
                            onTranslateStart = { onTranslateSectionStart(section) }
                        )
                    }
                }
            }

            LibrarySubTab.TRANSLATED_PAGES -> {
                val filteredPages = remember(translatedPages, effectiveQuery, activeChapterFilter) {
                    val q = effectiveQuery.trim().lowercase()
                    val scoped = if (activeChapterFilter != null) {
                        translatedPages.filter {
                            it.pageNumber in activeChapterFilter.startPdfPage..activeChapterFilter.endPdfPage
                        }
                    } else {
                        translatedPages
                    }
                    if (q.isEmpty()) {
                        scoped
                    } else {
                        scoped.filter {
                            it.frenchTitle.lowercase().contains(q) ||
                                it.frenchMarkdown.lowercase().contains(q) ||
                                it.pageNumber.toString() == q
                        }
                    }
                }

                if (filteredPages.isEmpty()) {
                    EmptyNoticeCard(text = stringResource(R.string.no_translated_pages))
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredPages, key = { "${it.documentId}_${it.pageNumber}" }) { page ->
                            TranslatedPageCard(
                                page = page,
                                onOpen = { onOpenPage(page.pageNumber) },
                                onToggleFavorite = { onToggleFavorite(page) },
                                onExport = { onExportSinglePage(page) },
                                onDelete = { onDeleteTranslatedPage(page.pageNumber) }
                            )
                        }
                    }
                }
            }

            LibrarySubTab.FAVORITES -> {
                val filteredBookmarks = remember(bookmarks, effectiveQuery, activeChapterFilter, bookmarkFilter) {
                    val q = effectiveQuery.trim().lowercase()
                    bookmarks.filter { b ->
                        val matchesFilter = when (bookmarkFilter) {
                            LibraryBookmarkFilter.ALL -> true
                            LibraryBookmarkFilter.PASSAGES -> b.bookmarkType == BookmarkType.PASSAGE
                            LibraryBookmarkFilter.CHAPTERS -> b.bookmarkType == BookmarkType.CHAPTER
                        }
                        val matchesChap = activeChapterFilter == null ||
                            b.chapterId == activeChapterFilter.id ||
                            b.pageNumber in activeChapterFilter.startPdfPage..activeChapterFilter.endPdfPage
                        val matchesText = q.isEmpty() ||
                            b.title.lowercase().contains(q) ||
                            b.excerpt.lowercase().contains(q) ||
                            b.note.lowercase().contains(q) ||
                            b.pageNumber.toString() == q
                        matchesFilter && matchesChap && matchesText
                    }
                }

                val filteredUnmirroredFavorites = remember(
                    unmirroredFavorites,
                    effectiveQuery,
                    activeChapterFilter,
                    bookmarkFilter
                ) {
                    if (bookmarkFilter == LibraryBookmarkFilter.CHAPTERS) {
                        emptyList()
                    } else {
                        val q = effectiveQuery.trim().lowercase()
                        unmirroredFavorites.filter { fav ->
                            val matchesChap = activeChapterFilter == null ||
                                fav.pageNumber in activeChapterFilter.startPdfPage..activeChapterFilter.endPdfPage
                            val matchesText = q.isEmpty() ||
                                fav.frenchTitle.lowercase().contains(q) ||
                                fav.documentTitle.lowercase().contains(q) ||
                                fav.frenchMarkdown.lowercase().contains(q) ||
                                fav.pageNumber.toString() == q
                            matchesChap && matchesText
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = bookmarkFilter == LibraryBookmarkFilter.ALL,
                        onClick = { bookmarkFilter = LibraryBookmarkFilter.ALL },
                        label = { Text("Tous ($totalBookmarksCount)") },
                        modifier = Modifier.testTag("lib_bookmark_filter_all")
                    )
                    FilterChip(
                        selected = bookmarkFilter == LibraryBookmarkFilter.PASSAGES,
                        onClick = { bookmarkFilter = LibraryBookmarkFilter.PASSAGES },
                        label = {
                            val pCount = bookmarks.count { it.bookmarkType == BookmarkType.PASSAGE } +
                                unmirroredFavorites.size
                            Text("Passages ($pCount)")
                        },
                        modifier = Modifier.testTag("lib_bookmark_filter_passages")
                    )
                    FilterChip(
                        selected = bookmarkFilter == LibraryBookmarkFilter.CHAPTERS,
                        onClick = { bookmarkFilter = LibraryBookmarkFilter.CHAPTERS },
                        label = {
                            val cCount = bookmarks.count { it.bookmarkType == BookmarkType.CHAPTER }
                            Text("Chapitres ($cCount)")
                        },
                        modifier = Modifier.testTag("lib_bookmark_filter_chapters")
                    )
                }

                if (filteredBookmarks.isEmpty() && filteredUnmirroredFavorites.isEmpty()) {
                    EmptyNoticeCard(text = stringResource(R.string.no_favorite_pages))
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredBookmarks, key = { "bm_${it.id}" }) { bookmark ->
                            BookmarkItemCard(
                                bookmark = bookmark,
                                onOpen = { onOpenBookmark(bookmark) },
                                onDelete = { onDeleteBookmark(bookmark) }
                            )
                        }
                        items(filteredUnmirroredFavorites, key = { "fav_${it.documentId}_${it.pageNumber}" }) { fav ->
                            FavoritePageCard(
                                favorite = fav,
                                onOpenInReader = {
                                    onOpenFavorite(fav) { fallback ->
                                        offlinePreviewFavorite = fallback
                                    }
                                },
                                onQuickOfflineRead = { offlinePreviewFavorite = fav },
                                onExport = { onExportSinglePage(fav) },
                                onRemoveFavorite = { onToggleFavorite(fav) }
                            )
                        }
                    }
                }
            }

            LibrarySubTab.HISTORY -> {
                val filteredHistory = remember(translationHistory, effectiveQuery, activeChapterFilter) {
                    val q = effectiveQuery.trim().lowercase()
                    val scoped = if (activeChapterFilter != null) {
                        translationHistory.filter {
                            it.pageNumber in activeChapterFilter.startPdfPage..activeChapterFilter.endPdfPage
                        }
                    } else {
                        translationHistory
                    }
                    if (q.isEmpty()) {
                        scoped
                    } else {
                        scoped.filter {
                            it.frenchTitle.lowercase().contains(q) ||
                                it.documentTitle.lowercase().contains(q) ||
                                it.frenchMarkdown.lowercase().contains(q) ||
                                it.pageNumber.toString() == q
                        }
                    }
                }

                if (translationHistory.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { showClearHistoryConfirm = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                }

                if (filteredHistory.isEmpty()) {
                    EmptyNoticeCard(text = stringResource(R.string.no_history_entries))
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredHistory, key = { it.id }) { entry ->
                            val isFav = (entry.documentId to entry.pageNumber) in favoriteKeySet
                            HistoryEntryCard(
                                entry = entry,
                                isFavorite = isFav,
                                onOpen = { onOpenHistoryEntry(entry) },
                                onBookmark = { onBookmarkHistoryEntry(entry) },
                                onExport = { onExportHistoryEntry(entry) },
                                onDelete = { onDeleteHistoryEntry(entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text(stringResource(R.string.action_clear_history)) },
            text = {
                Text("Supprimer toutes les entrées du journal d’historique Room ? Les pages déjà traduites et vos favoris hors-ligne restent conservés.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryConfirm = false
                        onClearAllHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text("Vider")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    offlinePreviewFavorite?.let { fav ->
        OfflineFavoriteDialog(
            favorite = fav,
            fontScale = fontScale,
            onExport = {
                offlinePreviewFavorite = null
                onExportSinglePage(fav)
            },
            onDismiss = { offlinePreviewFavorite = null }
        )
    }
}

@Composable
private fun EmptyNoticeCard(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}

@Composable
private fun SectionCard(
    section: BookSection,
    translatedCount: Int,
    totalCount: Int,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onRead: () -> Unit,
    onTranslateStart: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_card_${section.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "pp. ${section.startPdfPage}–${section.endPdfPage}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = if (translatedCount > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$translatedCount / $totalCount trad.",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (translatedCount > 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("bookmark_chapter_${section.id}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) {
                                Icons.Default.Bookmark
                            } else {
                                Icons.Default.BookmarkBorder
                            },
                            contentDescription = if (isBookmarked) {
                                stringResource(R.string.action_remove_favorite)
                            } else {
                                stringResource(R.string.action_add_favorite)
                            },
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = section.titleFr,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = section.arabicTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = section.descriptionFr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRead,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("open_section_${section.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ouvrir")
                }
                FilledTonalButton(
                    onClick = onTranslateStart,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("translate_section_${section.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Traduire 3 pages")
                }
            }
        }
    }
}

@Composable
private fun TranslatedPageCard(
    page: TranslatedPageEntity,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("translated_page_card_${page.pageNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Page ${page.pageNumber} — ${page.frenchTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (page.summaryFr.isNotBlank()) {
                    Text(
                        text = page.summaryFr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("favorite_cached_page_${page.pageNumber}")
            ) {
                Icon(
                    imageVector = if (page.isFavorite) {
                        Icons.Default.Bookmark
                    } else {
                        Icons.Default.BookmarkBorder
                    },
                    contentDescription = stringResource(
                        if (page.isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite
                    ),
                    tint = if (page.isFavorite) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(
                onClick = onExport,
                modifier = Modifier.testTag("export_cached_page_${page.pageNumber}")
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "Exporter en PDF",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_cached_page_${page.pageNumber}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Supprimer la traduction",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FavoritePageCard(
    favorite: TranslatedPageEntity,
    onOpenInReader: () -> Unit,
    onQuickOfflineRead: () -> Unit,
    onExport: () -> Unit,
    onRemoveFavorite: () -> Unit
) {
    Card(
        onClick = onOpenInReader,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("favorite_card_${favorite.documentId}_${favorite.pageNumber}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Page ${favorite.pageNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OfflinePin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Hors-ligne",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Text(
                text = favorite.frenchTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = favorite.documentTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (favorite.summaryFr.isNotBlank()) {
                Text(
                    text = favorite.summaryFr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onQuickOfflineRead,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("read_favorite_offline_${favorite.pageNumber}")
                ) {
                    Text("Lire hors-ligne")
                }
                FilledTonalButton(
                    onClick = onOpenInReader,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Lecteur")
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onExport) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "Exporter ce favori en PDF",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onRemoveFavorite,
                    modifier = Modifier.testTag("remove_favorite_${favorite.pageNumber}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.action_remove_favorite),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineFavoriteDialog(
    favorite: TranslatedPageEntity,
    fontScale: Float,
    onExport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = favorite.frenchTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${favorite.documentTitle} • Page ${favorite.pageNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FormattedFrenchContent(
                    markdown = favorite.frenchMarkdown,
                    fontScale = fontScale
                )
            }
        },
        confirmButton = {
            Button(onClick = onExport) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Exporter PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun HistoryEntryCard(
    entry: TranslationHistoryEntryEntity,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onBookmark: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedDate = remember(entry.createdAt) {
        SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.FRENCH).format(Date(entry.createdAt))
    }
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_entry_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (entry.isBatchTranslation) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Lot",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "p. ${entry.pageNumber} — ${entry.frenchTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.documentTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.summaryFr.isNotBlank()) {
                    Text(
                        text = entry.summaryFr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onBookmark,
                modifier = Modifier.testTag("bookmark_history_entry_${entry.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) {
                        Icons.Default.Bookmark
                    } else {
                        Icons.Default.BookmarkBorder
                    },
                    contentDescription = stringResource(R.string.action_add_favorite),
                    tint = if (isFavorite) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(
                onClick = onExport,
                modifier = Modifier.testTag("export_history_entry_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "Exporter cette entrée en PDF",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_history_entry_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Supprimer de l’historique",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

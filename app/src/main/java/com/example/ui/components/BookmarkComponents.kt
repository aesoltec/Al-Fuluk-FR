package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.BookSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BookmarkFilter {
    ALL,
    PASSAGES,
    CHAPTERS
}

/**
 * Extracts concise passage candidates (headings, quotes, paragraphs) from a translated
 * page so the user can bookmark a specific passage in one tap.
 */
fun extractBookmarkPassageSuggestions(markdown: String, maxSuggestions: Int = 5): List<String> {
    if (markdown.isBlank()) return emptyList()
    val cleanedLines = markdown.lines()
        .map { line ->
            line.trim()
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
                .removePrefix("> ")
                .removePrefix("- ")
                .replace(Regex("\\*{1,3}([^*]+)\\*{1,3}"), "$1")
                .trim()
        }
        .filter { line ->
            line.length >= 12 &&
                !line.startsWith("```") &&
                !line.startsWith("|") &&
                !line.startsWith("M1 ") &&
                !line.startsWith("[")
        }
        .distinct()
    return cleanedLines.take(maxSuggestions).map { line ->
        if (line.length > 140) line.take(137).trimEnd() + "…" else line
    }
}

@Composable
fun AddBookmarkDialog(
    pageNumber: Int,
    cachedPage: TranslatedPageEntity?,
    currentSection: BookSection?,
    onSavePassage: (title: String, excerpt: String, note: String) -> Unit,
    onSaveChapter: (section: BookSection, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember(pageNumber, currentSection?.id) {
        mutableStateOf(BookmarkType.PASSAGE)
    }
    val suggestions = remember(cachedPage?.frenchMarkdown) {
        extractBookmarkPassageSuggestions(cachedPage?.frenchMarkdown.orEmpty())
    }
    var titleInput by remember(pageNumber, cachedPage?.frenchTitle) {
        mutableStateOf(cachedPage?.frenchTitle?.ifBlank { "Page $pageNumber" } ?: "Page $pageNumber")
    }
    var excerptInput by remember(pageNumber, cachedPage?.summaryFr) {
        mutableStateOf(cachedPage?.summaryFr?.take(160).orEmpty())
    }
    var noteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(text = stringResource(R.string.bookmark_dialog_title))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentSection != null) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedType == BookmarkType.PASSAGE,
                            onClick = { selectedType = BookmarkType.PASSAGE },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("bookmark_type_passage")
                        ) {
                            Text("Passage (p. $pageNumber)", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = selectedType == BookmarkType.CHAPTER,
                            onClick = { selectedType = BookmarkType.CHAPTER },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("bookmark_type_chapter")
                        ) {
                            Text("Chapitre", maxLines = 1)
                        }
                    }
                }

                if (selectedType == BookmarkType.CHAPTER && currentSection != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = currentSection.titleFr,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${currentSection.arabicTitle} • pp. ${currentSection.startPdfPage}–${currentSection.endPdfPage}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = currentSection.descriptionFr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Intitulé du repère") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bookmark_title_input")
                    )

                    if (suggestions.isNotEmpty()) {
                        Text(
                            text = "Passages de la page (appuyer pour sélectionner) :",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suggestions.forEachIndexed { idx, snippet ->
                                FilterChip(
                                    selected = excerptInput == snippet,
                                    onClick = { excerptInput = snippet },
                                    label = {
                                        Text(
                                            text = snippet.take(42) + if (snippet.length > 42) "…" else "",
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("bookmark_passage_chip_$idx")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = excerptInput,
                        onValueChange = { excerptInput = it },
                        label = { Text("Passage / extrait ciblé") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bookmark_excerpt_input")
                    )
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note personnelle (optionnelle)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bookmark_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chapter = currentSection
                    if (selectedType == BookmarkType.CHAPTER && chapter != null) {
                        onSaveChapter(chapter, noteInput)
                    } else {
                        onSavePassage(titleInput, excerptInput, noteInput)
                    }
                },
                modifier = Modifier.testTag("confirm_save_bookmark_button")
            ) {
                Text(stringResource(R.string.action_save_bookmark))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksDrawerSheet(
    bookmarks: List<BookmarkEntity>,
    onOpenBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onAddCurrentBookmark: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filter by remember { mutableStateOf(BookmarkFilter.ALL) }

    val passageCount = remember(bookmarks) {
        bookmarks.count { it.bookmarkType == BookmarkType.PASSAGE }
    }
    val chapterCount = remember(bookmarks) {
        bookmarks.count { it.bookmarkType == BookmarkType.CHAPTER }
    }
    val filteredBookmarks = remember(bookmarks, filter) {
        when (filter) {
            BookmarkFilter.ALL -> bookmarks
            BookmarkFilter.PASSAGES -> bookmarks.filter { it.bookmarkType == BookmarkType.PASSAGE }
            BookmarkFilter.CHAPTERS -> bookmarks.filter { it.bookmarkType == BookmarkType.CHAPTER }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.bookmarks_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onAddCurrentBookmark()
                    },
                    modifier = Modifier.testTag("sheet_add_bookmark_button")
                ) {
                    Text("+ Marquer ici")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == BookmarkFilter.ALL,
                    onClick = { filter = BookmarkFilter.ALL },
                    label = { Text("Tous (${bookmarks.size})") },
                    modifier = Modifier.testTag("bookmark_filter_all")
                )
                FilterChip(
                    selected = filter == BookmarkFilter.PASSAGES,
                    onClick = { filter = BookmarkFilter.PASSAGES },
                    label = { Text("Passages ($passageCount)") },
                    modifier = Modifier.testTag("bookmark_filter_passages")
                )
                FilterChip(
                    selected = filter == BookmarkFilter.CHAPTERS,
                    onClick = { filter = BookmarkFilter.CHAPTERS },
                    label = { Text("Chapitres ($chapterCount)") },
                    modifier = Modifier.testTag("bookmark_filter_chapters")
                )
            }

            if (filteredBookmarks.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.no_bookmarks_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(filteredBookmarks, key = { it.id }) { bookmark ->
                        BookmarkItemCard(
                            bookmark = bookmark,
                            onOpen = {
                                onDismiss()
                                onOpenBookmark(bookmark)
                            },
                            onDelete = { onDeleteBookmark(bookmark) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BookmarkItemCard(
    bookmark: BookmarkEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isChapter = bookmark.bookmarkType == BookmarkType.CHAPTER
    val formattedDate = remember(bookmark.createdAt) {
        SimpleDateFormat("dd MMM • HH:mm", Locale.FRENCH).format(Date(bookmark.createdAt))
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isChapter) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("bookmark_card_${bookmark.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (isChapter) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isChapter) {
                        Icons.AutoMirrored.Filled.MenuBook
                    } else {
                        Icons.Default.FormatQuote
                    },
                    contentDescription = null,
                    tint = if (isChapter) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(8.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (isChapter) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val badgeLabel = if (isChapter) {
                            val end = bookmark.endPageNumber
                            if (end != null) {
                                "Chapitre • pp. ${bookmark.pageNumber}–$end"
                            } else {
                                "Chapitre • p. ${bookmark.pageNumber}"
                            }
                        } else {
                            "Passage • p. ${bookmark.pageNumber}"
                        }
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isChapter) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (bookmark.excerpt.isNotBlank()) {
                    Text(
                        text = "« ${bookmark.excerpt} »",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (bookmark.note.isNotBlank()) {
                    Text(
                        text = "Note : ${bookmark.note}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_bookmark_${bookmark.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Supprimer le signet",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

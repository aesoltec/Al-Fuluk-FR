package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TranslatedPageEntity
import com.example.data.model.ActiveDocument
import com.example.data.model.BookSection
import com.example.data.model.TreatiseCatalog

@Composable
fun TreatiseTopSearchBar(
    query: String,
    selectedChapterId: String?,
    activeDocument: ActiveDocument?,
    translatedPages: List<TranslatedPageEntity>,
    onQueryChange: (String) -> Unit,
    onSelectChapterFilter: (String?) -> Unit,
    onOpenPage: (Int) -> Unit,
    onOpenSection: (BookSection) -> Unit,
    onTranslatePageDirect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var showChapterChips by remember { mutableStateOf(false) }
    var isResultsExpanded by remember { mutableStateOf(false) }

    val isBundled = activeDocument?.isBundledTreatise == true
    val maxPage = activeDocument?.pageCount ?: 1
    val normalizedQuery = query.trim().lowercase()
    val selectedChapter = remember(selectedChapterId, isBundled) {
        if (isBundled && selectedChapterId != null) {
            TreatiseCatalog.sections.firstOrNull { it.id == selectedChapterId }
        } else {
            null
        }
    }

    val matchingSections = remember(normalizedQuery, selectedChapterId, isBundled) {
        if (!isBundled) {
            emptyList()
        } else {
            TreatiseCatalog.sections.filter { sec ->
                val matchesChapter = selectedChapterId == null || sec.id == selectedChapterId
                val matchesText = normalizedQuery.isEmpty() ||
                    sec.titleFr.lowercase().contains(normalizedQuery) ||
                    sec.arabicTitle.lowercase().contains(normalizedQuery) ||
                    sec.descriptionFr.lowercase().contains(normalizedQuery) ||
                    normalizedQuery.toIntOrNull()?.let { it in sec.startPdfPage..sec.endPdfPage } == true
                matchesChapter && matchesText
            }
        }
    }

    val matchingPages = remember(normalizedQuery, selectedChapter, translatedPages) {
        val scopedPages = if (selectedChapter != null) {
            translatedPages.filter { it.pageNumber in selectedChapter.startPdfPage..selectedChapter.endPdfPage }
        } else {
            translatedPages
        }
        val filtered = if (normalizedQuery.isEmpty()) {
            scopedPages
        } else {
            scopedPages.filter { page ->
                page.frenchTitle.lowercase().contains(normalizedQuery) ||
                    page.summaryFr.lowercase().contains(normalizedQuery) ||
                    page.frenchMarkdown.lowercase().contains(normalizedQuery) ||
                    page.pageNumber.toString() == normalizedQuery
            }
        }
        filtered.sortedBy { it.pageNumber }
    }

    val directPageCandidate = remember(normalizedQuery, maxPage) {
        normalizedQuery.toIntOrNull()?.takeIf { it in 1..maxPage }
    }

    val translatedPageSet = remember(translatedPages) {
        translatedPages.map { it.pageNumber }.toSet()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (isResultsExpanded || normalizedQuery.isNotEmpty() || selectedChapter != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.top_search_hint),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))

                BasicTextField(
                    value = query,
                    onValueChange = {
                        onQueryChange(it)
                        isResultsExpanded = true
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            isResultsExpanded = true
                            focusManager.clearFocus()
                        }
                    ),
                    decorationBox = { innerTextField ->
                        if (query.isEmpty()) {
                            Text(
                                text = selectedChapter?.let {
                                    "Mots-clés dans « ${it.titleFr} »…"
                                } ?: stringResource(R.string.top_search_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                isResultsExpanded = true
                            }
                        }
                        .testTag("top_search_bar_input")
                )

                if (isBundled) {
                    IconButton(
                        onClick = {
                            showChapterChips = !showChapterChips
                            isResultsExpanded = true
                        },
                        modifier = Modifier.testTag("top_search_chapter_filter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = stringResource(R.string.top_search_filter_chapters),
                            tint = if (showChapterChips || selectedChapter != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (query.isNotEmpty() || selectedChapterId != null) {
                    IconButton(
                        onClick = {
                            onQueryChange("")
                            onSelectChapterFilter(null)
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.testTag("top_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Effacer la recherche"
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showChapterChips && isBundled,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedChapterId == null,
                    onClick = {
                        onSelectChapterFilter(null)
                        isResultsExpanded = true
                    },
                    label = { Text("Tous les chapitres") },
                    modifier = Modifier.testTag("chapter_chip_all")
                )
                TreatiseCatalog.sections.forEach { section ->
                    FilterChip(
                        selected = selectedChapterId == section.id,
                        onClick = {
                            val next = if (selectedChapterId == section.id) null else section.id
                            onSelectChapterFilter(next)
                            isResultsExpanded = true
                        },
                        label = { Text(section.titleFr, maxLines = 1) },
                        modifier = Modifier.testTag("chapter_chip_${section.id}")
                    )
                }
            }
        }

        val shouldShowResultsPanel = isResultsExpanded &&
            (normalizedQuery.isNotEmpty() || selectedChapter != null)

        AnimatedVisibility(
            visible = shouldShowResultsPanel,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("top_search_results_panel")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val summaryText = buildString {
                            if (isBundled) {
                                append("${matchingSections.size} chapitre(s) • ")
                            }
                            append("${matchingPages.size} page(s) traduite(s)")
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = {
                                isResultsExpanded = false
                                focusManager.clearFocus()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("top_search_collapse_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Masquer")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        if (directPageCandidate != null) {
                            item(key = "direct_page_$directPageCandidate") {
                                val isTranslated = directPageCandidate in translatedPageSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            isResultsExpanded = false
                                            focusManager.clearFocus()
                                            onOpenPage(directPageCandidate)
                                            if (!isTranslated) {
                                                onTranslatePageDirect(directPageCandidate)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("search_direct_page_$directPageCandidate"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isTranslated) {
                                            Icons.AutoMirrored.Filled.MenuBook
                                        } else {
                                            Icons.Default.Translate
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isTranslated) {
                                            "Ouvrir la page $directPageCandidate dans le lecteur"
                                        } else {
                                            "Aller à la page $directPageCandidate et la traduire"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }

                        if (matchingSections.isNotEmpty()) {
                            item(key = "header_chapters") {
                                Text(
                                    text = "Chapitres du traité",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            items(matchingSections, key = { "sec_${it.id}" }) { section ->
                                val translatedInSec = (section.startPdfPage..section.endPdfPage)
                                    .count { it in translatedPageSet }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            isResultsExpanded = false
                                            focusManager.clearFocus()
                                            onOpenSection(section)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                        .testTag("search_result_section_${section.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = section.titleFr,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${section.arabicTitle} • pp. ${section.startPdfPage}–${section.endPdfPage} ($translatedInSec trad.)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (matchingPages.isNotEmpty()) {
                            item(key = "header_pages") {
                                Text(
                                    text = "Pages traduites correspondantes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            items(matchingPages, key = { "page_${it.documentId}_${it.pageNumber}" }) { page ->
                                val snippet = remember(page.frenchMarkdown, normalizedQuery) {
                                    extractSearchSnippet(page.frenchMarkdown, normalizedQuery)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            isResultsExpanded = false
                                            focusManager.clearFocus()
                                            onOpenPage(page.pageNumber)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                        .testTag("search_result_page_${page.pageNumber}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (page.isFavorite) {
                                            Icons.Default.Bookmark
                                        } else {
                                            Icons.Default.Translate
                                        },
                                        contentDescription = null,
                                        tint = if (page.isFavorite) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "p. ${page.pageNumber} — ${page.frenchTitle}",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (snippet.isNotBlank()) {
                                            Text(
                                                text = snippet,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (matchingSections.isEmpty() && matchingPages.isEmpty() && directPageCandidate == null) {
                            item(key = "no_results") {
                                Text(
                                    text = "Aucun chapitre ni texte traduit ne correspond à « $query ». Essayez un numéro de page (1–$maxPage) ou traduisez d’autres pages.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun extractSearchSnippet(markdown: String, query: String): String {
    val clean = markdown
        .replace(Regex("[#*>`|]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (clean.isEmpty()) return ""
    if (query.isBlank()) return clean.take(120)

    val idx = clean.lowercase().indexOf(query)
    if (idx < 0) return clean.take(120)
    val start = (idx - 35).coerceAtLeast(0)
    val end = (idx + query.length + 75).coerceAtMost(clean.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < clean.length) "…" else ""
    return prefix + clean.substring(start, end).trim() + suffix
}

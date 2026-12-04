package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.export.PdfExportOptions
import com.example.data.local.TranslatedPageEntity
import com.example.data.model.ExportScope
import com.example.data.model.PdfExportStyle
import com.example.data.model.TreatiseCatalog
import com.example.ui.ExportUiState
import com.example.ui.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    uiState: MainUiState,
    translatedPages: List<TranslatedPageEntity>,
    onTranslateRange: (Int, Int) -> Unit,
    onTranslateSections: (Set<String>) -> Unit = {},
    onRequestSavePdf: (suggestedName: String, options: PdfExportOptions) -> Unit,
    onRequestSharePdf: (suggestedName: String, options: PdfExportOptions) -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val doc = uiState.activeDocument
    val maxPage = doc?.pageCount ?: 1
    val isBundled = doc?.isBundledTreatise == true

    var scope by remember(doc?.id) {
        mutableStateOf(
            if (isBundled) ExportScope.SELECTED_CHAPTER
            else if (translatedPages.size > 1) ExportScope.ALL_TRANSLATED
            else ExportScope.CURRENT_PAGE
        )
    }
    var customStartInput by remember(uiState.currentPage) {
        mutableStateOf(uiState.currentPage.toString())
    }
    var customEndInput by remember(uiState.currentPage, maxPage) {
        mutableStateOf((uiState.currentPage + 3).coerceAtMost(maxPage).toString())
    }
    val initialSectionId = remember(uiState.currentPage, isBundled) {
        if (isBundled) {
            TreatiseCatalog.findSectionForPage(uiState.currentPage)?.id ?: TreatiseCatalog.sections[4].id
        } else {
            TreatiseCatalog.sections[2].id
        }
    }
    var selectedSectionIds by remember(doc?.id) {
        mutableStateOf(setOf(initialSectionId))
    }

    var includeCover by remember { mutableStateOf(true) }
    var includeOrigMarkers by remember { mutableStateOf(true) }
    var exportStyle by remember { mutableStateOf(PdfExportStyle.CLASSIC_SERIF) }

    val customStart = (customStartInput.toIntOrNull() ?: uiState.currentPage).coerceIn(1, maxPage)
    val customEnd = (customEndInput.toIntOrNull() ?: customStart).coerceIn(customStart, maxPage)

    val translatedPageNumberSet = remember(translatedPages) {
        translatedPages.map { it.pageNumber }.toSet()
    }
    val selectedChapterSections = remember(selectedSectionIds, isBundled) {
        if (isBundled) TreatiseCatalog.findSectionsByIds(selectedSectionIds) else emptyList()
    }
    val selectedChapterPageNumbers = remember(selectedSectionIds, isBundled) {
        if (isBundled) TreatiseCatalog.resolvePageNumbersForSections(selectedSectionIds) else emptySet()
    }

    val pagesToExport = remember(
        scope,
        translatedPages,
        uiState.currentPage,
        customStart,
        customEnd,
        selectedChapterPageNumbers
    ) {
        val sorted = translatedPages.sortedBy { it.pageNumber }
        when (scope) {
            ExportScope.CURRENT_PAGE -> sorted.filter { it.pageNumber == uiState.currentPage }
            ExportScope.CUSTOM_RANGE -> sorted.filter { it.pageNumber in customStart..customEnd }
            ExportScope.SELECTED_CHAPTER -> sorted.filter { it.pageNumber in selectedChapterPageNumbers }
            ExportScope.ALL_TRANSLATED -> sorted
        }
    }

    val missingPagesCount = remember(
        scope,
        customStart,
        customEnd,
        selectedChapterPageNumbers,
        uiState.currentPage,
        translatedPageNumberSet
    ) {
        when (scope) {
            ExportScope.CURRENT_PAGE -> if (uiState.currentPage in translatedPageNumberSet) 0 else 1
            ExportScope.CUSTOM_RANGE -> (customStart..customEnd).count { it !in translatedPageNumberSet }
            ExportScope.SELECTED_CHAPTER -> selectedChapterPageNumbers.count { it !in translatedPageNumberSet }
            ExportScope.ALL_TRANSLATED -> 0
        }
    }

    val suggestedFileName = remember(doc, pagesToExport, scope, selectedChapterSections) {
        val base = (doc?.id ?: "al_fuluk").take(20)
        when {
            scope == ExportScope.SELECTED_CHAPTER && selectedChapterSections.size == 1 -> {
                "${base}_${selectedChapterSections.first().id}_fr.pdf"
            }
            scope == ExportScope.SELECTED_CHAPTER && selectedChapterSections.size > 1 -> {
                "${base}_${selectedChapterSections.size}_chapitres_fr.pdf"
            }
            pagesToExport.isEmpty() -> "${base}_fr.pdf"
            else -> {
                val minP = pagesToExport.minOf { it.pageNumber }
                val maxP = pagesToExport.maxOf { it.pageNumber }
                if (minP == maxP) "${base}_fr_p$minP.pdf" else "${base}_fr_p${minP}_$maxP.pdf"
            }
        }
    }

    val currentOptions = PdfExportOptions(
        documentTitle = doc?.title ?: stringResource(R.string.default_book_title),
        documentSubtitle = doc?.subtitle ?: stringResource(R.string.default_book_subtitle),
        pages = pagesToExport,
        includeCoverPage = includeCover,
        includeOriginalPageMarkers = includeOrigMarkers,
        style = exportStyle,
        includedChapterTitles = if (scope == ExportScope.SELECTED_CHAPTER) {
            selectedChapterSections.map { it.titleFr }
        } else {
            emptyList()
        }
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.export_studio_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.export_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Feedback banner
        when (val exportState = uiState.exportState) {
            is ExportUiState.Success -> {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissStatus) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            is ExportUiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissStatus) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            else -> Unit
        }

        // Scope selection card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Contenu à inclure",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                ScopeOptionRow(
                    selected = scope == ExportScope.CURRENT_PAGE,
                    title = "Page active (p. ${uiState.currentPage})",
                    onClick = { scope = ExportScope.CURRENT_PAGE },
                    tag = "scope_current_page"
                )
                ScopeOptionRow(
                    selected = scope == ExportScope.ALL_TRANSLATED,
                    title = "Toutes les pages traduites (${translatedPages.size})",
                    onClick = { scope = ExportScope.ALL_TRANSLATED },
                    tag = "scope_all_translated"
                )
                ScopeOptionRow(
                    selected = scope == ExportScope.CUSTOM_RANGE,
                    title = "Plage de pages personnalisée",
                    onClick = { scope = ExportScope.CUSTOM_RANGE },
                    tag = "scope_custom_range"
                )

                if (scope == ExportScope.CUSTOM_RANGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customStartInput,
                            onValueChange = { v -> customStartInput = v.filter { it.isDigit() } },
                            label = { Text("De") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_range_start_input")
                        )
                        OutlinedTextField(
                            value = customEndInput,
                            onValueChange = { v -> customEndInput = v.filter { it.isDigit() } },
                            label = { Text("À") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_range_end_input")
                        )
                    }
                }

                if (isBundled) {
                    ScopeOptionRow(
                        selected = scope == ExportScope.SELECTED_CHAPTER,
                        title = "Chapitres spécifiques (${selectedChapterSections.size}/${TreatiseCatalog.sections.size})",
                        onClick = { scope = ExportScope.SELECTED_CHAPTER },
                        tag = "scope_chapter"
                    )

                    if (scope == ExportScope.SELECTED_CHAPTER) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedChapterSections.size} chapitre(s) • ${pagesToExport.size} page(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = {
                                            selectedSectionIds = TreatiseCatalog.sections.map { it.id }.toSet()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("export_select_all_chapters_button")
                                    ) {
                                        Text("Tout choisir")
                                    }
                                    TextButton(
                                        onClick = { selectedSectionIds = emptySet() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("export_clear_chapters_button")
                                    ) {
                                        Text("Tout effacer")
                                    }
                                }
                            }

                            TreatiseCatalog.sections.forEach { sec ->
                                val isChecked = sec.id in selectedSectionIds
                                val totalSecPages = (sec.endPdfPage - sec.startPdfPage) + 1
                                val readySecPages = (sec.startPdfPage..sec.endPdfPage)
                                    .count { it in translatedPageNumberSet }
                                Surface(
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (isChecked) 1.dp else 0.7.dp,
                                        color = if (isChecked) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedSectionIds = if (isChecked) {
                                                selectedSectionIds - sec.id
                                            } else {
                                                selectedSectionIds + sec.id
                                            }
                                        }
                                        .testTag("chapter_export_checkbox_${sec.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedSectionIds = if (checked) {
                                                    selectedSectionIds + sec.id
                                                } else {
                                                    selectedSectionIds - sec.id
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sec.titleFr,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${sec.arabicTitle} • pp. ${sec.startPdfPage}–${sec.endPdfPage} ($readySecPages/$totalSecPages prêt)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (missingPagesCount > 0 && uiState.batchProgress == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "$missingPagesCount page(s) de cette sélection ne sont pas encore traduites en français.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (scope == ExportScope.CURRENT_PAGE ||
                                scope == ExportScope.CUSTOM_RANGE ||
                                scope == ExportScope.SELECTED_CHAPTER
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        when (scope) {
                                            ExportScope.CURRENT_PAGE -> onTranslateRange(uiState.currentPage, uiState.currentPage)
                                            ExportScope.CUSTOM_RANGE -> onTranslateRange(customStart, customEnd)
                                            ExportScope.SELECTED_CHAPTER -> {
                                                if (selectedSectionIds.isNotEmpty()) {
                                                    onTranslateSections(selectedSectionIds)
                                                }
                                            }
                                            ExportScope.ALL_TRANSLATED -> Unit
                                        }
                                    },
                                    modifier = Modifier.testTag("translate_missing_before_export_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Translate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Traduire les pages manquantes")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Formatting & typography options
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Mise en forme & style du PDF",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.export_include_cover),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeCover,
                        onCheckedChange = { includeCover = it },
                        modifier = Modifier.testTag("switch_include_cover")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.export_include_orig_pages),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeOrigMarkers,
                        onCheckedChange = { includeOrigMarkers = it },
                        modifier = Modifier.testTag("switch_orig_markers")
                    )
                }

                ScopeOptionRow(
                    selected = exportStyle == PdfExportStyle.CLASSIC_SERIF,
                    title = stringResource(R.string.export_classic_style),
                    onClick = { exportStyle = PdfExportStyle.CLASSIC_SERIF },
                    tag = "style_classic_serif"
                )
                ScopeOptionRow(
                    selected = exportStyle == PdfExportStyle.MODERN_CLEAN,
                    title = stringResource(R.string.export_modern_style),
                    onClick = { exportStyle = PdfExportStyle.MODERN_CLEAN },
                    tag = "style_modern_clean"
                )
            }
        }

        // Export summary + CTA buttons
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (pagesToExport.isEmpty()) {
                        "Aucune page traduite prête dans cette sélection."
                    } else {
                        "${pagesToExport.size} page(s) traduite(s) prête(s) à être exportée(s) — $suggestedFileName"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                val isExporting = uiState.exportState is ExportUiState.Exporting
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onRequestSavePdf(suggestedFileName, currentOptions) },
                        enabled = pagesToExport.isNotEmpty() && !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_save_pdf_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_save_pdf))
                    }

                    OutlinedButton(
                        onClick = { onRequestSharePdf(suggestedFileName, currentOptions) },
                        enabled = pagesToExport.isNotEmpty() && !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_share_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_share_pdf))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ScopeOptionRow(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

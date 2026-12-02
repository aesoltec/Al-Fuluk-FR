package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
    onRequestSavePdf: (suggestedName: String, options: PdfExportOptions) -> Unit,
    onRequestSharePdf: (suggestedName: String, options: PdfExportOptions) -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val doc = uiState.activeDocument
    val maxPage = doc?.pageCount ?: 1
    val isBundled = doc?.isBundledTreatise == true

    var scope by remember {
        mutableStateOf(
            if (translatedPages.size > 1) ExportScope.ALL_TRANSLATED else ExportScope.CURRENT_PAGE
        )
    }
    var customStartInput by remember(uiState.currentPage) {
        mutableStateOf(uiState.currentPage.toString())
    }
    var customEndInput by remember(uiState.currentPage, maxPage) {
        mutableStateOf((uiState.currentPage + 3).coerceAtMost(maxPage).toString())
    }
    var selectedSectionId by remember { mutableStateOf(TreatiseCatalog.sections[2].id) }
    var sectionMenuExpanded by remember { mutableStateOf(false) }

    var includeCover by remember { mutableStateOf(true) }
    var includeOrigMarkers by remember { mutableStateOf(true) }
    var exportStyle by remember { mutableStateOf(PdfExportStyle.CLASSIC_SERIF) }

    val customStart = (customStartInput.toIntOrNull() ?: uiState.currentPage).coerceIn(1, maxPage)
    val customEnd = (customEndInput.toIntOrNull() ?: customStart).coerceIn(customStart, maxPage)

    val pagesToExport = remember(
        scope,
        translatedPages,
        uiState.currentPage,
        customStart,
        customEnd,
        selectedSectionId
    ) {
        val sorted = translatedPages.sortedBy { it.pageNumber }
        when (scope) {
            ExportScope.CURRENT_PAGE -> sorted.filter { it.pageNumber == uiState.currentPage }
            ExportScope.CUSTOM_RANGE -> sorted.filter { it.pageNumber in customStart..customEnd }
            ExportScope.SELECTED_CHAPTER -> {
                val sec = TreatiseCatalog.sections.firstOrNull { it.id == selectedSectionId }
                if (sec != null) {
                    sorted.filter { it.pageNumber in sec.startPdfPage..sec.endPdfPage }
                } else {
                    emptyList()
                }
            }
            ExportScope.ALL_TRANSLATED -> sorted
        }
    }

    val missingPagesCount = remember(scope, customStart, customEnd, selectedSectionId, uiState.currentPage, translatedPages) {
        val translatedNums = translatedPages.map { it.pageNumber }.toSet()
        when (scope) {
            ExportScope.CURRENT_PAGE -> if (uiState.currentPage in translatedNums) 0 else 1
            ExportScope.CUSTOM_RANGE -> (customStart..customEnd).count { it !in translatedNums }
            ExportScope.SELECTED_CHAPTER -> {
                val sec = TreatiseCatalog.sections.firstOrNull { it.id == selectedSectionId }
                if (sec != null) {
                    (sec.startPdfPage..sec.endPdfPage).count { it !in translatedNums }
                } else {
                    0
                }
            }
            ExportScope.ALL_TRANSLATED -> 0
        }
    }

    val suggestedFileName = remember(doc, pagesToExport, scope) {
        val base = (doc?.id ?: "al_fuluk").take(20)
        if (pagesToExport.isEmpty()) {
            "${base}_fr.pdf"
        } else {
            val minP = pagesToExport.minOf { it.pageNumber }
            val maxP = pagesToExport.maxOf { it.pageNumber }
            if (minP == maxP) "${base}_fr_p$minP.pdf" else "${base}_fr_p${minP}_$maxP.pdf"
        }
    }

    val currentOptions = PdfExportOptions(
        documentTitle = doc?.title ?: stringResource(R.string.default_book_title),
        documentSubtitle = doc?.subtitle ?: stringResource(R.string.default_book_subtitle),
        pages = pagesToExport,
        includeCoverPage = includeCover,
        includeOriginalPageMarkers = includeOrigMarkers,
        style = exportStyle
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
                        title = "Par chapitre du traité",
                        onClick = { scope = ExportScope.SELECTED_CHAPTER },
                        tag = "scope_chapter"
                    )

                    if (scope == ExportScope.SELECTED_CHAPTER) {
                        val activeSec = TreatiseCatalog.sections.firstOrNull { it.id == selectedSectionId }
                            ?: TreatiseCatalog.sections.first()
                        ExposedDropdownMenuBox(
                            expanded = sectionMenuExpanded,
                            onExpandedChange = { sectionMenuExpanded = it },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            OutlinedTextField(
                                value = "${activeSec.titleFr} (pp. ${activeSec.startPdfPage}–${activeSec.endPdfPage})",
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = sectionMenuExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = sectionMenuExpanded,
                                onDismissRequest = { sectionMenuExpanded = false }
                            ) {
                                TreatiseCatalog.sections.forEach { sec ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${sec.titleFr} (pp. ${sec.startPdfPage}–${sec.endPdfPage})")
                                        },
                                        onClick = {
                                            selectedSectionId = sec.id
                                            sectionMenuExpanded = false
                                        }
                                    )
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
                            if (scope == ExportScope.CURRENT_PAGE || scope == ExportScope.CUSTOM_RANGE) {
                                FilledTonalButton(
                                    onClick = {
                                        val from = if (scope == ExportScope.CURRENT_PAGE) uiState.currentPage else customStart
                                        val to = if (scope == ExportScope.CURRENT_PAGE) uiState.currentPage else customEnd
                                        onTranslateRange(from, to)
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

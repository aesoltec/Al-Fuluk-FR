package com.example.ui

import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.export.PdfExportOptions
import com.example.data.local.TranslatedPageEntity
import com.example.data.model.MainTab
import com.example.data.model.PdfExportStyle
import com.example.ui.components.TreatiseTopSearchBar
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AlFulukTheme
import kotlinx.coroutines.launch

@Composable
fun AlFulukApp(
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val translatedPages by viewModel.translatedPages.collectAsStateWithLifecycle()
    val favoritePages by viewModel.favoritePages.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val translationHistory by viewModel.translationHistory.collectAsStateWithLifecycle()
    val currentTranslation by viewModel.currentPageTranslation.collectAsStateWithLifecycle()
    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val arabicAudioState by viewModel.arabicAudioState.collectAsStateWithLifecycle()

    var pendingExportOptions by remember { mutableStateOf<PdfExportOptions?>(null) }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExternalPdf(uri)
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val options = pendingExportOptions
        if (uri != null && options != null) {
            viewModel.exportToUri(uri, options)
        }
        pendingExportOptions = null
    }

    LaunchedEffect(uiState.exportState) {
        when (val exportState = uiState.exportState) {
            is ExportUiState.Success -> {
                snackbarHostState.showSnackbar(exportState.message)
            }
            is ExportUiState.Error -> {
                snackbarHostState.showSnackbar(exportState.message)
            }
            else -> Unit
        }
    }

    BackHandler(enabled = uiState.currentTab != MainTab.READER) {
        viewModel.selectTab(MainTab.READER)
    }

    val triggerSavePdf: (String, PdfExportOptions) -> Unit = { suggestedName, options ->
        pendingExportOptions = options
        createPdfLauncher.launch(suggestedName)
    }

    val triggerSharePdf: (String, PdfExportOptions) -> Unit = { suggestedName, options ->
        viewModel.exportForShare(suggestedName, options) { file ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, options.documentTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Partager le PDF traduit"))
        }
    }

    AlFulukTheme(zenSepiaMode = readerPreferences.zenSepiaMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = uiState.currentTab == MainTab.READER,
                            onClick = { viewModel.selectTab(MainTab.READER) },
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = stringResource(R.string.nav_reader)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_reader)) },
                            modifier = Modifier.testTag("nav_reader")
                        )
                        NavigationBarItem(
                            selected = uiState.currentTab == MainTab.LIBRARY,
                            onClick = { viewModel.selectTab(MainTab.LIBRARY) },
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ListAlt,
                                    contentDescription = stringResource(R.string.nav_library)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            modifier = Modifier.testTag("nav_library")
                        )
                        NavigationBarItem(
                            selected = uiState.currentTab == MainTab.EXPORT,
                            onClick = { viewModel.selectTab(MainTab.EXPORT) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = stringResource(R.string.nav_export)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_export)) },
                            modifier = Modifier.testTag("nav_export")
                        )
                        NavigationBarItem(
                            selected = uiState.currentTab == MainTab.SETTINGS,
                            onClick = { viewModel.selectTab(MainTab.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = stringResource(R.string.nav_settings)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            modifier = Modifier.testTag("nav_settings")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        NavigationRailItem(
                            selected = uiState.currentTab == MainTab.READER,
                            onClick = { viewModel.selectTab(MainTab.READER) },
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = stringResource(R.string.nav_reader)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_reader)) },
                            modifier = Modifier.testTag("nav_reader")
                        )
                        NavigationRailItem(
                            selected = uiState.currentTab == MainTab.LIBRARY,
                            onClick = { viewModel.selectTab(MainTab.LIBRARY) },
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ListAlt,
                                    contentDescription = stringResource(R.string.nav_library)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            modifier = Modifier.testTag("nav_library")
                        )
                        NavigationRailItem(
                            selected = uiState.currentTab == MainTab.EXPORT,
                            onClick = { viewModel.selectTab(MainTab.EXPORT) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = stringResource(R.string.nav_export)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_export)) },
                            modifier = Modifier.testTag("nav_export")
                        )
                        NavigationRailItem(
                            selected = uiState.currentTab == MainTab.SETTINGS,
                            onClick = { viewModel.selectTab(MainTab.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = stringResource(R.string.nav_settings)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            modifier = Modifier.testTag("nav_settings")
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (!uiState.isLoadingDocument && uiState.documentError == null) {
                        TreatiseTopSearchBar(
                            query = uiState.searchQuery,
                            selectedChapterId = uiState.selectedChapterFilterId,
                            activeDocument = uiState.activeDocument,
                            translatedPages = translatedPages,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSelectChapterFilter = viewModel::selectChapterFilter,
                            onOpenPage = { pageNum ->
                                viewModel.goToPage(pageNum, switchToReader = true)
                            },
                            onOpenSection = { section ->
                                viewModel.goToPage(section.startPdfPage, switchToReader = true)
                            },
                            onTranslatePageDirect = { pageNum ->
                                viewModel.goToPage(pageNum, switchToReader = true)
                                viewModel.translateCurrentPage()
                            }
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            uiState.isLoadingDocument -> {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                            }

                            uiState.documentError != null -> {
                                Text(
                                    text = uiState.documentError.orEmpty(),
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                                )
                            }

                            else -> {
                                when (uiState.currentTab) {
                                MainTab.READER -> {
                                    ReaderScreen(
                                        uiState = uiState,
                                        cachedPage = currentTranslation,
                                        bookmarks = bookmarks,
                                        onSetViewMode = viewModel::setViewMode,
                                        onPreviousPage = viewModel::previousPage,
                                        onNextPage = viewModel::nextPage,
                                        onGoToPage = { viewModel.goToPage(it) },
                                        onTranslatePage = viewModel::translateCurrentPage,
                                        onCancelTranslation = viewModel::cancelSingleTranslation,
                                        onTranslateRange = { from, to ->
                                            viewModel.translatePageRange(from, to)
                                        },
                                        onCancelBatch = viewModel::cancelBatchTranslation,
                                        onClearBatchError = viewModel::clearBatchError,
                                        onToggleAutoTranslate = viewModel::toggleAutoTranslate,
                                        onToggleFavorite = viewModel::toggleCurrentPageFavorite,
                                        onSavePassageBookmark = viewModel::addPassageBookmark,
                                        onSaveChapterBookmark = viewModel::addChapterBookmark,
                                        onOpenBookmark = viewModel::openBookmark,
                                        onDeleteBookmark = viewModel::deleteBookmark,
                                        onOpenExternalPdf = {
                                            openPdfLauncher.launch(arrayOf("application/pdf"))
                                        },
                                        onExportCurrentPagePdf = {
                                            val doc = uiState.activeDocument
                                            val page = currentTranslation
                                            if (doc != null && page != null) {
                                                val options = PdfExportOptions(
                                                    documentTitle = doc.title,
                                                    documentSubtitle = doc.subtitle,
                                                    pages = listOf(page),
                                                    includeCoverPage = false,
                                                    includeOriginalPageMarkers = true,
                                                    style = PdfExportStyle.CLASSIC_SERIF
                                                )
                                                triggerSavePdf("${doc.id}_fr_p${page.pageNumber}.pdf", options)
                                            } else {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        "Traduisez d’abord cette page avant de l’exporter."
                                                    )
                                                }
                                            }
                                        },
                                        fontScale = readerPreferences.fontSizeScale,
                                        arabicAudioState = arabicAudioState,
                                        onToggleArabicAudio = viewModel::toggleArabicAudio,
                                        onStopArabicAudio = viewModel::stopArabicAudio,
                                        onSelectArabicSpeechRate = viewModel::setArabicSpeechRate,
                                        onDismissArabicAudioError = viewModel::dismissArabicAudioError,
                                        onOpenTtsSettings = {
                                            val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                                            val fallbackIntent = Intent("com.android.settings.TTS_SETTINGS")
                                            runCatching { context.startActivity(installIntent) }
                                                .onFailure {
                                                    runCatching { context.startActivity(fallbackIntent) }
                                                        .onFailure {
                                                            runCatching {
                                                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                                            }
                                                        }
                                                }
                                        },
                                        onOpenSettings = { viewModel.selectTab(MainTab.SETTINGS) }
                                    )
                                }

                                MainTab.LIBRARY -> {
                                    LibraryScreen(
                                        activeDocument = uiState.activeDocument,
                                        translatedPages = translatedPages,
                                        favoritePages = favoritePages,
                                        bookmarks = bookmarks,
                                        translationHistory = translationHistory,
                                        onOpenPage = { pageNum ->
                                            viewModel.goToPage(pageNum, switchToReader = true)
                                        },
                                        onTranslateSectionStart = { section ->
                                            val to = (section.startPdfPage + 2).coerceAtMost(section.endPdfPage)
                                            viewModel.goToPage(section.startPdfPage, switchToReader = true)
                                            viewModel.translatePageRange(section.startPdfPage, to)
                                        },
                                        onDeleteTranslatedPage = viewModel::deleteTranslatedPage,
                                        onExportSinglePage = { page ->
                                            val options = PdfExportOptions(
                                                documentTitle = page.documentTitle,
                                                documentSubtitle = "Traduction française — Page ${page.pageNumber}",
                                                pages = listOf(page),
                                                includeCoverPage = false,
                                                includeOriginalPageMarkers = true,
                                                style = PdfExportStyle.CLASSIC_SERIF
                                            )
                                            triggerSavePdf("${page.documentId}_fr_p${page.pageNumber}.pdf", options)
                                        },
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onOpenFavorite = viewModel::openFavorite,
                                        onToggleChapterBookmark = viewModel::toggleChapterBookmark,
                                        onOpenBookmark = viewModel::openBookmark,
                                        onDeleteBookmark = viewModel::deleteBookmark,
                                        onBookmarkHistoryEntry = viewModel::saveHistoryEntryAsFavorite,
                                        onOpenHistoryEntry = viewModel::openHistoryEntry,
                                        onExportHistoryEntry = { entry ->
                                            val page = TranslatedPageEntity(
                                                documentId = entry.documentId,
                                                documentTitle = entry.documentTitle,
                                                pageNumber = entry.pageNumber,
                                                frenchTitle = entry.frenchTitle,
                                                frenchMarkdown = entry.frenchMarkdown,
                                                summaryFr = entry.summaryFr,
                                                updatedAt = entry.createdAt
                                            )
                                            val options = PdfExportOptions(
                                                documentTitle = entry.documentTitle,
                                                documentSubtitle = "Historique de traduction — Page ${entry.pageNumber}",
                                                pages = listOf(page),
                                                includeCoverPage = false,
                                                includeOriginalPageMarkers = true,
                                                style = PdfExportStyle.CLASSIC_SERIF
                                            )
                                            triggerSavePdf("${entry.documentId}_fr_p${entry.pageNumber}.pdf", options)
                                        },
                                        onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                                        onClearAllHistory = viewModel::clearAllHistory,
                                        onOpenExternalPdf = {
                                            openPdfLauncher.launch(arrayOf("application/pdf"))
                                        },
                                        onRestoreBundledTreatise = viewModel::openBundledTreatise,
                                        fontScale = readerPreferences.fontSizeScale,
                                        searchQuery = uiState.searchQuery,
                                        selectedChapterFilterId = uiState.selectedChapterFilterId,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onClearChapterFilter = { viewModel.selectChapterFilter(null) }
                                    )
                                }

                                MainTab.EXPORT -> {
                                    ExportScreen(
                                        uiState = uiState,
                                        translatedPages = translatedPages,
                                        onTranslateRange = { from, to ->
                                            viewModel.translatePageRange(from, to)
                                        },
                                        onTranslateSections = viewModel::translateMissingPagesForSections,
                                        onRequestSavePdf = triggerSavePdf,
                                        onRequestSharePdf = triggerSharePdf,
                                        onDismissStatus = viewModel::clearExportStatus
                                    )
                                }

                                MainTab.SETTINGS -> {
                                    SettingsScreen(
                                        readerPreferences = readerPreferences,
                                        autoTranslateEnabled = uiState.autoTranslateEnabled,
                                        onFontScaleChange = viewModel::setFontSizeScale,
                                        onZenSepiaModeChange = viewModel::setZenSepiaMode,
                                        onArabicSpeechRateChange = viewModel::setArabicSpeechRate,
                                        onToggleAutoTranslate = viewModel::toggleAutoTranslate,
                                        onResetPreferences = viewModel::resetReaderPreferences
                                    )
                                }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.BookmarkType
import com.example.data.local.TranslatedPageEntity
import com.example.data.model.BookSection
import com.example.data.model.TreatiseCatalog
import com.example.data.model.ViewMode
import com.example.data.model.calculateChapterScrollProgress
import com.example.ui.ArabicAudioStatus
import com.example.ui.ArabicAudioUiState
import com.example.ui.BatchTranslationProgress
import com.example.ui.MainUiState
import com.example.ui.PageBitmapState
import com.example.ui.PageTranslationState
import com.example.ui.components.AddBookmarkDialog
import com.example.ui.components.ArabicAudioCompanionBar
import com.example.ui.components.BookmarksDrawerSheet
import com.example.ui.components.ChapterScrollProgressBar
import com.example.ui.components.FormattedFrenchContent

@Composable
fun ReaderScreen(
    uiState: MainUiState,
    cachedPage: TranslatedPageEntity?,
    bookmarks: List<BookmarkEntity> = emptyList(),
    onSetViewMode: (ViewMode) -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onGoToPage: (Int) -> Unit,
    onTranslatePage: () -> Unit,
    onCancelTranslation: () -> Unit,
    onTranslateRange: (Int, Int) -> Unit,
    onCancelBatch: () -> Unit,
    onClearBatchError: () -> Unit,
    onToggleAutoTranslate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSavePassageBookmark: (pageNumber: Int, title: String, excerpt: String, note: String) -> Unit = { _, _, _, _ -> },
    onSaveChapterBookmark: (section: BookSection, note: String) -> Unit = { _, _ -> },
    onOpenBookmark: (BookmarkEntity) -> Unit = {},
    onDeleteBookmark: (BookmarkEntity) -> Unit = {},
    onOpenExternalPdf: () -> Unit,
    onExportCurrentPagePdf: () -> Unit,
    fontScale: Float = 1.0f,
    arabicAudioState: ArabicAudioUiState = ArabicAudioUiState(),
    onToggleArabicAudio: () -> Unit = {},
    onStopArabicAudio: () -> Unit = {},
    onSelectArabicSpeechRate: (Float) -> Unit = {},
    onDismissArabicAudioError: () -> Unit = {},
    onOpenTtsSettings: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val doc = uiState.activeDocument
    val currentSection = if (doc?.isBundledTreatise == true) {
        TreatiseCatalog.findSectionForPage(uiState.currentPage)
    } else {
        null
    }
    val isCurrentPageBookmarked = remember(bookmarks, doc?.id, uiState.currentPage, currentSection?.id, cachedPage?.isFavorite) {
        cachedPage?.isFavorite == true || bookmarks.any { b ->
            b.documentId == doc?.id && (
                (b.bookmarkType == BookmarkType.PASSAGE && b.pageNumber == uiState.currentPage) ||
                    (b.bookmarkType == BookmarkType.CHAPTER && currentSection != null && b.chapterId == currentSection.id)
                )
        }
    }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }

    val translationScrollState = rememberScrollState()
    LaunchedEffect(uiState.currentPage) {
        translationScrollState.scrollTo(0)
    }

    val isScrollableContentVisible = uiState.viewMode != ViewMode.ORIGINAL && (
        cachedPage != null ||
            (uiState.translationState is PageTranslationState.Translating &&
                uiState.translationState.partialMarkdown.isNotBlank())
        )
    val chapterProgress by remember(
        uiState.currentPage,
        doc?.pageCount,
        doc?.title,
        currentSection,
        isScrollableContentVisible,
        uiState.viewMode,
        translationScrollState
    ) {
        derivedStateOf {
            calculateChapterScrollProgress(
                currentPage = uiState.currentPage,
                totalDocumentPages = doc?.pageCount ?: 1,
                currentSection = currentSection,
                documentTitle = doc?.title ?: "",
                scrollValue = translationScrollState.value,
                scrollMaxValue = translationScrollState.maxValue,
                hasScrollableText = isScrollableContentVisible,
                isOriginalOnlyMode = uiState.viewMode == ViewMode.ORIGINAL
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Document header + quick actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc?.title ?: stringResource(R.string.default_book_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sectionTitle = if (doc?.isBundledTreatise == true) {
                    TreatiseCatalog.findSectionForPage(uiState.currentPage)?.titleFr
                } else {
                    doc?.subtitle
                }
                if (!sectionTitle.isNullOrBlank()) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = { showBookmarksSheet = true },
                    modifier = Modifier.testTag("open_bookmarks_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmarks,
                        contentDescription = stringResource(R.string.action_open_bookmarks),
                        tint = if (bookmarks.isNotEmpty()) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = { showAddBookmarkDialog = true },
                    enabled = doc != null,
                    modifier = Modifier.testTag("add_bookmark_header_button")
                ) {
                    Icon(
                        imageVector = if (isCurrentPageBookmarked) {
                            Icons.Default.Bookmark
                        } else {
                            Icons.Default.BookmarkAdd
                        },
                        contentDescription = stringResource(R.string.action_add_favorite),
                        tint = if (isCurrentPageBookmarked) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = onOpenExternalPdf,
                    modifier = Modifier.testTag("open_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FileOpen,
                        contentDescription = stringResource(R.string.action_open_pdf)
                    )
                }
                IconButton(
                    onClick = { showBatchDialog = true },
                    enabled = doc != null,
                    modifier = Modifier.testTag("batch_translate_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = stringResource(R.string.action_translate_range)
                    )
                }
                IconButton(
                    onClick = onExportCurrentPagePdf,
                    enabled = cachedPage != null,
                    modifier = Modifier.testTag("quick_export_page_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = stringResource(R.string.action_export_page)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("reader_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.nav_settings)
                    )
                }
            }
        }

        // Visual chapter reading progress indicator based on scroll position
        ChapterScrollProgressBar(progress = chapterProgress)

        // View mode switcher + Auto-translation toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                val modes = listOf(
                    ViewMode.SPLIT to stringResource(R.string.mode_split),
                    ViewMode.FRENCH to stringResource(R.string.mode_french),
                    ViewMode.ORIGINAL to stringResource(R.string.mode_original)
                )
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = uiState.viewMode == mode,
                        onClick = { onSetViewMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        modifier = Modifier.testTag("view_mode_${mode.name.lowercase()}")
                    ) {
                        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            FilterChip(
                selected = uiState.autoTranslateEnabled,
                onClick = onToggleAutoTranslate,
                label = { Text("Auto") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("auto_translate_chip")
            )
        }

        // Arabic TextToSpeech companion bar (visible while extracting, speaking, paused, errored, or cached)
        ArabicAudioCompanionBar(
            audioState = arabicAudioState,
            currentPage = uiState.currentPage,
            onPlayOrPause = onToggleArabicAudio,
            onStop = onStopArabicAudio,
            onSelectSpeechRate = onSelectArabicSpeechRate,
            onOpenTtsSettings = onOpenTtsSettings,
            onDismissError = onDismissArabicAudioError
        )

        // Batch translation progress banner if active
        uiState.batchProgress?.let { progress ->
            BatchProgressBanner(progress = progress, onCancel = onCancelBatch)
        }

        uiState.batchError?.let { errorMsg ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearBatchError) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Main adaptive reading area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 700.dp
            when (uiState.viewMode) {
                ViewMode.ORIGINAL -> {
                    OriginalPageCard(
                        bitmapState = uiState.pageBitmapState,
                        pageNumber = uiState.currentPage,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                ViewMode.FRENCH -> {
                    FrenchTranslationCard(
                        pageNumber = uiState.currentPage,
                        cachedPage = cachedPage,
                        translationState = uiState.translationState,
                        fontScale = fontScale,
                        scrollState = translationScrollState,
                        onTranslatePage = onTranslatePage,
                        onCancelTranslation = onCancelTranslation,
                        onToggleFavorite = onToggleFavorite,
                        onExportPagePdf = onExportCurrentPagePdf,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                ViewMode.SPLIT -> {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OriginalPageCard(
                                bitmapState = uiState.pageBitmapState,
                                pageNumber = uiState.currentPage,
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight()
                            )
                            FrenchTranslationCard(
                                pageNumber = uiState.currentPage,
                                cachedPage = cachedPage,
                                translationState = uiState.translationState,
                                fontScale = fontScale,
                                scrollState = translationScrollState,
                                onTranslatePage = onTranslatePage,
                                onCancelTranslation = onCancelTranslation,
                                onToggleFavorite = onToggleFavorite,
                                onExportPagePdf = onExportCurrentPagePdf,
                                modifier = Modifier
                                    .weight(1.05f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OriginalPageCard(
                                bitmapState = uiState.pageBitmapState,
                                pageNumber = uiState.currentPage,
                                modifier = Modifier
                                    .weight(0.44f)
                                    .fillMaxWidth()
                            )
                            FrenchTranslationCard(
                                pageNumber = uiState.currentPage,
                                cachedPage = cachedPage,
                                translationState = uiState.translationState,
                                fontScale = fontScale,
                                scrollState = translationScrollState,
                                onTranslatePage = onTranslatePage,
                                onCancelTranslation = onCancelTranslation,
                                onToggleFavorite = onToggleFavorite,
                                onExportPagePdf = onExportCurrentPagePdf,
                                modifier = Modifier
                                    .weight(0.56f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Bottom pagination & primary translate bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = uiState.currentPage > 1,
                        modifier = Modifier.testTag("prev_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Page précédente"
                        )
                    }

                    AssistChip(
                        onClick = { showJumpDialog = true },
                        label = {
                            Text(
                                text = "p. ${uiState.currentPage}/${doc?.pageCount ?: 1}",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        modifier = Modifier.testTag("jump_page_chip")
                    )

                    IconButton(
                        onClick = onNextPage,
                        enabled = doc != null && uiState.currentPage < doc.pageCount,
                        modifier = Modifier.testTag("next_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Page suivante"
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isSpeakingCurrent = arabicAudioState.status is ArabicAudioStatus.Speaking &&
                        arabicAudioState.activePageNumber == uiState.currentPage
                    val isPreparingCurrent = arabicAudioState.status is ArabicAudioStatus.PreparingArabic &&
                        arabicAudioState.activePageNumber == uiState.currentPage
                    FilledTonalIconButton(
                        onClick = onToggleArabicAudio,
                        enabled = doc != null && !isPreparingCurrent,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isSpeakingCurrent) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isSpeakingCurrent) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier.testTag("toggle_arabic_tts_button")
                    ) {
                        if (isPreparingCurrent) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isSpeakingCurrent) {
                                    Icons.Default.Pause
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = stringResource(
                                    if (isSpeakingCurrent) R.string.audio_pause else R.string.audio_listen_arabic
                                )
                            )
                        }
                    }

                    when (uiState.translationState) {
                        is PageTranslationState.Translating -> {
                            OutlinedButton(
                                onClick = onCancelTranslation,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("cancel_translation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_cancel))
                            }
                        }

                        else -> {
                            Button(
                                onClick = onTranslatePage,
                                enabled = doc != null,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("translate_page_button")
                            ) {
                                Icon(
                                    imageVector = if (cachedPage == null) {
                                        Icons.Default.Translate
                                    } else {
                                        Icons.Default.Refresh
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (cachedPage == null) {
                                        "Traduire"
                                    } else {
                                        stringResource(R.string.action_retranslate_page)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog && doc != null) {
        JumpToPageDialog(
            currentPage = uiState.currentPage,
            maxPage = doc.pageCount,
            onConfirm = { target ->
                showJumpDialog = false
                onGoToPage(target)
            },
            onDismiss = { showJumpDialog = false }
        )
    }

    if (showBatchDialog && doc != null) {
        BatchTranslateDialog(
            currentPage = uiState.currentPage,
            maxPage = doc.pageCount,
            onConfirm = { from, to ->
                showBatchDialog = false
                onTranslateRange(from, to)
            },
            onDismiss = { showBatchDialog = false }
        )
    }

    if (showAddBookmarkDialog && doc != null) {
        AddBookmarkDialog(
            pageNumber = uiState.currentPage,
            cachedPage = cachedPage,
            currentSection = currentSection,
            onSavePassage = { title, excerpt, note ->
                showAddBookmarkDialog = false
                onSavePassageBookmark(uiState.currentPage, title, excerpt, note)
            },
            onSaveChapter = { section, note ->
                showAddBookmarkDialog = false
                onSaveChapterBookmark(section, note)
            },
            onDismiss = { showAddBookmarkDialog = false }
        )
    }

    if (showBookmarksSheet) {
        BookmarksDrawerSheet(
            bookmarks = bookmarks,
            onOpenBookmark = onOpenBookmark,
            onDeleteBookmark = onDeleteBookmark,
            onAddCurrentBookmark = { showAddBookmarkDialog = true },
            onDismiss = { showBookmarksSheet = false }
        )
    }
}

@Composable
private fun OriginalPageCard(
    bitmapState: PageBitmapState,
    pageNumber: Int,
    modifier: Modifier = Modifier
) {
    var scale by remember(pageNumber) { mutableFloatStateOf(1f) }
    var offset by remember(pageNumber) { mutableStateOf(Offset.Zero) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (bitmapState) {
                PageBitmapState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is PageBitmapState.Error -> {
                    Text(
                        text = bitmapState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                    )
                }

                is PageBitmapState.Ready -> {
                    val imageBitmap = remember(bitmapState.bitmap) {
                        bitmapState.bitmap.asImageBitmap()
                    }
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Page originale $pageNumber",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .pointerInput(pageNumber) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.2f
                                        }
                                    }
                                )
                            }
                            .pointerInput(pageNumber) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = nextScale
                                    offset = if (nextScale > 1.05f) {
                                        offset + pan
                                    } else {
                                        Offset.Zero
                                    }
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
            }

            // Badge top-start
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Original • p. $pageNumber",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (scale > 1.08f) {
                Surface(
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOutMap,
                            contentDescription = "Réinitialiser le zoom",
                            modifier = Modifier.size(14.dp)
                        )
                        Text("100%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun FrenchTranslationCard(
    pageNumber: Int,
    cachedPage: TranslatedPageEntity?,
    translationState: PageTranslationState,
    fontScale: Float,
    scrollState: ScrollState,
    onTranslatePage: () -> Unit,
    onCancelTranslation: () -> Unit,
    onToggleFavorite: () -> Unit,
    onExportPagePdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Card header bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Traduction française • p. $pageNumber",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (cachedPage != null && translationState !is PageTranslationState.Translating) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier.testTag("toggle_favorite_button")
                            ) {
                                Icon(
                                    imageVector = if (cachedPage.isFavorite) {
                                        Icons.Default.Bookmark
                                    } else {
                                        Icons.Default.BookmarkBorder
                                    },
                                    contentDescription = stringResource(
                                        if (cachedPage.isFavorite) {
                                            R.string.action_remove_favorite
                                        } else {
                                            R.string.action_add_favorite
                                        }
                                    ),
                                    tint = if (cachedPage.isFavorite) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            TextButton(
                                onClick = onExportPagePdf,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("inline_export_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF")
                            }
                        }
                    }
                }
            }

            if (translationState is PageTranslationState.Translating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(16.dp)
            ) {
                when {
                    translationState is PageTranslationState.Translating -> {
                        if (translationState.partialMarkdown.isBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(30.dp))
                                Text(
                                    text = stringResource(R.string.translating_status),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            FormattedFrenchContent(
                                markdown = translationState.partialMarkdown,
                                fontScale = fontScale
                            )
                        }
                    }

                    translationState is PageTranslationState.Error -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = translationState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            FilledTonalButton(onClick = onTranslatePage) {
                                Text("Réessayer la traduction")
                            }
                        }
                    }

                    cachedPage != null -> {
                        FormattedFrenchContent(
                            markdown = cachedPage.frenchMarkdown,
                            fontScale = fontScale
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.page_not_translated_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.page_not_translated_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onTranslatePage,
                                modifier = Modifier.testTag("empty_state_translate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_translate_page))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchProgressBanner(
    progress: BatchTranslationProgress,
    onCancel: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Traduction en lot : p. ${progress.currentPage} (${progress.completedInBatch}/${progress.totalInBatch})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
            LinearProgressIndicator(
                progress = {
                    (progress.completedInBatch.toFloat() / progress.totalInBatch.coerceAtLeast(1))
                        .coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun JumpToPageDialog(
    currentPage: Int,
    maxPage: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf(currentPage.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_go_to_page)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { value -> input = value.filter { it.isDigit() } },
                label = { Text("Numéro de page (1 à $maxPage)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("jump_page_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = input.toIntOrNull()?.coerceIn(1, maxPage) ?: currentPage
                    onConfirm(target)
                },
                modifier = Modifier.testTag("jump_page_confirm_button")
            ) {
                Text("Aller")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun BatchTranslateDialog(
    currentPage: Int,
    maxPage: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var fromInput by remember { mutableStateOf(currentPage.toString()) }
    var toInput by remember {
        mutableStateOf((currentPage + 4).coerceAtMost(maxPage).toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_translate_range)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Traduisez plusieurs pages consécutives en français tout en conservant leur mise en forme pour l’export PDF.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fromInput,
                        onValueChange = { v -> fromInput = v.filter { it.isDigit() } },
                        label = { Text("De la page") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_from_input")
                    )
                    OutlinedTextField(
                        value = toInput,
                        onValueChange = { v -> toInput = v.filter { it.isDigit() } },
                        label = { Text("À la page") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_to_input")
                    )
                }
                FilledTonalButton(
                    onClick = { onConfirm(1, maxPage) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_whole_document_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Traduire tout le document (1 → $maxPage)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val from = fromInput.toIntOrNull()?.coerceIn(1, maxPage) ?: currentPage
                    val to = toInput.toIntOrNull()?.coerceIn(from, maxPage) ?: from
                    onConfirm(from, to)
                },
                modifier = Modifier.testTag("batch_confirm_button")
            ) {
                Text("Lancer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

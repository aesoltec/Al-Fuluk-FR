package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.TranslationRepository
import com.example.data.audio.ArabicTtsController
import com.example.data.audio.ArabicTtsEngineState
import com.example.data.export.FrenchPdfExporter
import com.example.data.export.PdfExportOptions
import com.example.data.export.PdfExportResult
import com.example.data.local.AppDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.TranslatedPageEntity
import com.example.data.local.TranslationHistoryEntryEntity
import com.example.data.local.TranslationHistoryRepository
import com.example.data.local.VerifiedTreatiseLoader
import com.example.data.model.ActiveDocument
import com.example.data.model.BookSection
import com.example.data.model.ExportScope
import com.example.data.model.MainTab
import com.example.data.model.TreatiseCatalog
import com.example.data.model.ViewMode
import com.example.data.pdf.PdfDocumentManager
import com.example.data.preferences.ReaderPreferences
import com.example.data.preferences.ReaderPreferencesRepository
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface PageBitmapState {
    data object Loading : PageBitmapState
    data class Ready(val bitmap: Bitmap, val pageNumber: Int) : PageBitmapState
    data class Error(val message: String) : PageBitmapState
}

sealed interface PageTranslationState {
    data object Idle : PageTranslationState
    data class Translating(val partialMarkdown: String, val pageNumber: Int) : PageTranslationState
    data class Error(val message: String) : PageTranslationState
}

data class BatchTranslationProgress(
    val startPage: Int,
    val endPage: Int,
    val currentPage: Int,
    val completedInBatch: Int,
    val totalInBatch: Int
)

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data object Exporting : ExportUiState
    data class Success(val message: String, val result: PdfExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class MainUiState(
    val activeDocument: ActiveDocument? = null,
    val isLoadingDocument: Boolean = true,
    val documentError: String? = null,
    val currentPage: Int = 1,
    val currentTab: MainTab = MainTab.READER,
    val viewMode: ViewMode = ViewMode.SPLIT,
    val pageBitmapState: PageBitmapState = PageBitmapState.Loading,
    val translationState: PageTranslationState = PageTranslationState.Idle,
    val batchProgress: BatchTranslationProgress? = null,
    val batchError: String? = null,
    val autoTranslateEnabled: Boolean = true,
    val exportState: ExportUiState = ExportUiState.Idle,
    val searchQuery: String = "",
    val selectedChapterFilterId: String? = null
)

sealed interface ArabicAudioStatus {
    data object Idle : ArabicAudioStatus
    data class PreparingArabic(val pageNumber: Int) : ArabicAudioStatus
    data class Speaking(
        val pageNumber: Int,
        val chunkIndex: Int,
        val totalChunks: Int
    ) : ArabicAudioStatus
    data class Paused(
        val pageNumber: Int,
        val chunkIndex: Int,
        val totalChunks: Int
    ) : ArabicAudioStatus
    data class Error(
        val message: String,
        val isMissingArabicVoice: Boolean = false
    ) : ArabicAudioStatus
}

data class ArabicAudioUiState(
    val status: ArabicAudioStatus = ArabicAudioStatus.Idle,
    val activePageNumber: Int? = null,
    val speechRate: Float = 1.0f,
    val hasCachedArabicForCurrentPage: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val pdfManager = PdfDocumentManager(application)
    private val historyRepository = AppDatabase.getInstance(application).let { db ->
        TranslationHistoryRepository(
            pageDao = db.translatedPageDao(),
            historyDao = db.translationHistoryDao(),
            bookmarkDao = db.bookmarkDao(),
            arabicPageTextDao = db.arabicPageTextDao()
        )
    }
    private val translationRepo = TranslationRepository()
    private val arabicTtsController = ArabicTtsController(application)
    private val pdfExporter = FrenchPdfExporter(application)
    private val preferencesRepo = ReaderPreferencesRepository(application)

    val readerPreferences: StateFlow<ReaderPreferences> =
        preferencesRepo.preferences.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReaderPreferences()
        )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _translatedPages = MutableStateFlow<List<TranslatedPageEntity>>(emptyList())
    val translatedPages: StateFlow<List<TranslatedPageEntity>> = _translatedPages.asStateFlow()

    val translationHistory: StateFlow<List<TranslationHistoryEntryEntity>> =
        historyRepository.allHistory.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val favoritePages: StateFlow<List<TranslatedPageEntity>> =
        historyRepository.allFavorites.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        (historyRepository.allBookmarks ?: MutableStateFlow(emptyList())).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val currentPageTranslation: StateFlow<TranslatedPageEntity?> = combine(
        _uiState,
        _translatedPages
    ) { state, pages ->
        pages.firstOrNull { it.pageNumber == state.currentPage }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    private val _extractingArabicPage = MutableStateFlow<Int?>(null)
    private val _arabicAudioError = MutableStateFlow<Pair<String, Boolean>?>(null)
    private val _cachedArabicPages = MutableStateFlow<Set<Int>>(emptySet())

    val arabicAudioState: StateFlow<ArabicAudioUiState> = combine(
        arabicTtsController.state,
        _uiState,
        _extractingArabicPage,
        _arabicAudioError,
        _cachedArabicPages
    ) { ttsState: ArabicTtsEngineState,
        ui: MainUiState,
        extractingPage: Int?,
        manualError: Pair<String, Boolean>?,
        cachedPages: Set<Int> ->
        val status: ArabicAudioStatus = when {
            extractingPage != null -> ArabicAudioStatus.PreparingArabic(extractingPage)
            manualError != null -> ArabicAudioStatus.Error(manualError.first, manualError.second)
            ttsState.errorMessage != null -> ArabicAudioStatus.Error(
                message = ttsState.errorMessage,
                isMissingArabicVoice = ttsState.isMissingVoiceData
            )
            ttsState.isSpeaking && ttsState.activePageNumber != null -> ArabicAudioStatus.Speaking(
                pageNumber = ttsState.activePageNumber,
                chunkIndex = ttsState.currentChunkIndex,
                totalChunks = ttsState.totalChunks
            )
            ttsState.isPaused && ttsState.activePageNumber != null -> ArabicAudioStatus.Paused(
                pageNumber = ttsState.activePageNumber,
                chunkIndex = ttsState.currentChunkIndex,
                totalChunks = ttsState.totalChunks
            )
            else -> ArabicAudioStatus.Idle
        }
        ArabicAudioUiState(
            status = status,
            activePageNumber = extractingPage ?: ttsState.activePageNumber,
            speechRate = ttsState.speechRate,
            hasCachedArabicForCurrentPage = ui.currentPage in cachedPages
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArabicAudioUiState()
    )

    private var documentObserverJob: Job? = null
    private var arabicObserverJob: Job? = null
    private var arabicExtractionJob: Job? = null
    private var renderJob: Job? = null
    private var singleTranslationJob: Job? = null
    private var autoTranslateCheckJob: Job? = null
    private var batchTranslationJob: Job? = null
    private var seedBundledJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepo.preferences.collectLatest { prefs ->
                _uiState.update { it.copy(autoTranslateEnabled = prefs.autoTranslateEnabled) }
                if (kotlin.math.abs(arabicTtsController.state.value.speechRate - prefs.arabicSpeechRate) > 0.01f) {
                    arabicTtsController.setSpeechRate(prefs.arabicSpeechRate)
                }
            }
        }
        openBundledTreatise()
    }

    fun openBundledTreatise() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDocument = true, documentError = null) }
            try {
                val doc = pdfManager.openBundledTreatise()
                activateDocument(doc, initialPage = 1)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingDocument = false,
                        documentError = e.localizedMessage ?: "Erreur d’ouverture du document."
                    )
                }
            }
        }
    }

    fun importExternalPdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDocument = true, documentError = null) }
            try {
                val doc = pdfManager.importExternalPdf(uri)
                activateDocument(doc, initialPage = 1)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingDocument = false,
                        documentError = e.localizedMessage ?: "Impossible d’importer ce fichier PDF."
                    )
                }
            }
        }
    }

    private fun activateDocument(doc: ActiveDocument, initialPage: Int) {
        singleTranslationJob?.cancel()
        autoTranslateCheckJob?.cancel()
        batchTranslationJob?.cancel()
        seedBundledJob?.cancel()
        arabicExtractionJob?.cancel()
        _extractingArabicPage.value = null
        _arabicAudioError.value = null
        arabicTtsController.stop()

        documentObserverJob?.cancel()
        documentObserverJob = viewModelScope.launch {
            historyRepository.observePagesForDocument(doc.id).collectLatest { pages ->
                _translatedPages.value = pages
            }
        }

        arabicObserverJob?.cancel()
        _cachedArabicPages.value = emptySet()
        arabicObserverJob = viewModelScope.launch {
            historyRepository.observeArabicTextsForDocument(doc.id)?.collectLatest { items ->
                _cachedArabicPages.value = items.map { it.pageNumber }.toSet()
            }
        }

        val clampedPage = initialPage.coerceIn(1, doc.pageCount.coerceAtLeast(1))
        _uiState.update {
            it.copy(
                activeDocument = doc,
                isLoadingDocument = false,
                documentError = null,
                currentPage = clampedPage,
                translationState = PageTranslationState.Idle,
                batchProgress = null,
                batchError = null,
                selectedChapterFilterId = if (doc.isBundledTreatise) it.selectedChapterFilterId else null
            )
        }
        loadPageBitmap(doc, clampedPage)

        if (doc.isBundledTreatise) {
            seedBundledJob = viewModelScope.launch {
                try {
                    val prefs = preferencesRepo.preferences.first()
                    val firstCached = historyRepository.getCachedPage(doc.id, 1)
                    if (prefs.verifiedSeedVersion < ReaderPreferences.CURRENT_VERIFIED_SEED_VERSION || firstCached == null) {
                        val verifiedPages = withContext(Dispatchers.IO) {
                            VerifiedTreatiseLoader.loadBundledPages(getApplication<Application>().assets)
                        }
                        historyRepository.seedVerifiedBundledPages(doc, verifiedPages)
                        preferencesRepo.setVerifiedSeedVersion(ReaderPreferences.CURRENT_VERIFIED_SEED_VERSION)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("AlFulukSeed", "Failed to seed verified treatise pages", e)
                }
                val active = _uiState.value.activeDocument
                if (active?.id == doc.id) {
                    maybeAutoTranslate(active, _uiState.value.currentPage)
                }
            }
        } else {
            maybeAutoTranslate(doc, clampedPage)
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectChapterFilter(chapterId: String?) {
        _uiState.update { it.copy(selectedChapterFilterId = chapterId) }
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setFontSizeScale(scale: Float) {
        viewModelScope.launch {
            preferencesRepo.setFontSizeScale(scale)
        }
    }

    fun setZenSepiaMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setZenSepiaMode(enabled)
        }
    }

    fun resetReaderPreferences() {
        viewModelScope.launch {
            preferencesRepo.resetDefaults()
        }
    }

    fun toggleAutoTranslate() {
        val next = !_uiState.value.autoTranslateEnabled
        _uiState.update { it.copy(autoTranslateEnabled = next) }
        viewModelScope.launch {
            preferencesRepo.setAutoTranslateEnabled(next)
        }
        val doc = _uiState.value.activeDocument
        if (next && doc != null) {
            maybeAutoTranslate(doc, _uiState.value.currentPage)
        }
    }

    fun goToPage(pageNumber: Int, switchToReader: Boolean = false) {
        val doc = _uiState.value.activeDocument ?: return
        val clamped = pageNumber.coerceIn(1, doc.pageCount.coerceAtLeast(1))
        if (clamped == _uiState.value.currentPage && !switchToReader) return

        val pageChanged = clamped != _uiState.value.currentPage
        if (pageChanged) {
            singleTranslationJob?.cancel()
            autoTranslateCheckJob?.cancel()
            arabicExtractionJob?.cancel()
            _extractingArabicPage.value = null
            _arabicAudioError.value = null
            arabicTtsController.stop()
        }
        _uiState.update {
            it.copy(
                currentPage = clamped,
                currentTab = if (switchToReader) MainTab.READER else it.currentTab,
                translationState = if (pageChanged) {
                    PageTranslationState.Idle
                } else {
                    it.translationState
                }
            )
        }
        if (pageChanged) {
            loadPageBitmap(doc, clamped)
            maybeAutoTranslate(doc, clamped)
        }
    }

    private fun maybeAutoTranslate(doc: ActiveDocument, pageNumber: Int) {
        if (!_uiState.value.autoTranslateEnabled) return
        if (_uiState.value.batchProgress != null) return
        autoTranslateCheckJob?.cancel()
        autoTranslateCheckJob = viewModelScope.launch {
            if (doc.isBundledTreatise) {
                seedBundledJob?.join()
            }
            val cached = historyRepository.getCachedPage(doc.id, pageNumber)
            if (cached == null &&
                _uiState.value.activeDocument?.id == doc.id &&
                _uiState.value.currentPage == pageNumber &&
                _uiState.value.autoTranslateEnabled &&
                _uiState.value.translationState !is PageTranslationState.Translating
            ) {
                translateCurrentPage()
            }
        }
    }

    fun nextPage() {
        val state = _uiState.value
        val max = state.activeDocument?.pageCount ?: return
        if (state.currentPage < max) {
            goToPage(state.currentPage + 1)
        }
    }

    fun previousPage() {
        val state = _uiState.value
        if (state.currentPage > 1) {
            goToPage(state.currentPage - 1)
        }
    }

    private fun loadPageBitmap(doc: ActiveDocument, pageNumber: Int) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _uiState.update { it.copy(pageBitmapState = PageBitmapState.Loading) }
            try {
                val bitmap = pdfManager.renderPageForDisplay(doc.localFilePath, pageNumber)
                _uiState.update {
                    it.copy(pageBitmapState = PageBitmapState.Ready(bitmap, pageNumber))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        pageBitmapState = PageBitmapState.Error(
                            e.localizedMessage ?: "Erreur lors du rendu de la page $pageNumber."
                        )
                    )
                }
            }
        }
    }

    fun translateCurrentPage() {
        val doc = _uiState.value.activeDocument ?: return
        val targetPage = _uiState.value.currentPage
        singleTranslationJob?.cancel()

        singleTranslationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    translationState = PageTranslationState.Translating(
                        partialMarkdown = "",
                        pageNumber = targetPage
                    )
                )
            }
            try {
                val bitmap = pdfManager.renderPageForTranslation(doc.localFilePath, targetPage)
                val sectionHint = if (doc.isBundledTreatise) {
                    TreatiseCatalog.findSectionForPage(targetPage)?.let {
                        "${it.titleFr} (${it.arabicTitle})"
                    }
                } else {
                    null
                }

                var finalMarkdown = ""
                translationRepo.translatePageStream(
                    pageBitmap = bitmap,
                    pageNumber = targetPage,
                    totalPages = doc.pageCount,
                    documentTitle = doc.title,
                    sectionHint = sectionHint
                ).collect { accumulated ->
                    finalMarkdown = accumulated
                    _uiState.update {
                        if (it.currentPage == targetPage) {
                            it.copy(
                                translationState = PageTranslationState.Translating(
                                    partialMarkdown = accumulated,
                                    pageNumber = targetPage
                                )
                            )
                        } else {
                            it
                        }
                    }
                }

                historyRepository.saveTranslation(
                    document = doc,
                    pageNumber = targetPage,
                    frenchTitle = TranslationRepository.extractTitle(finalMarkdown, targetPage),
                    frenchMarkdown = finalMarkdown.trim(),
                    summaryFr = TranslationRepository.extractSummary(finalMarkdown),
                    isBatchTranslation = false
                )

                _uiState.update {
                    if (it.currentPage == targetPage) {
                        it.copy(translationState = PageTranslationState.Idle)
                    } else {
                        it
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AlFulukTranslate", "Page $targetPage translation timed out", e)
                _uiState.update {
                    it.copy(
                        translationState = PageTranslationState.Error(
                            "Délai d’attente dépassé pour la page $targetPage. Appuyez sur Réessayer."
                        )
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(translationState = PageTranslationState.Idle) }
                throw e
            } catch (e: Exception) {
                Log.e("AlFulukTranslate", "Page $targetPage translation failed", e)
                _uiState.update {
                    it.copy(
                        translationState = PageTranslationState.Error(
                            e.localizedMessage ?: "Échec de la traduction de la page $targetPage."
                        )
                    )
                }
            }
        }
    }

    fun cancelSingleTranslation() {
        singleTranslationJob?.cancel()
        _uiState.update { it.copy(translationState = PageTranslationState.Idle) }
    }

    fun translatePageRange(startPage: Int, endPage: Int, overwriteExisting: Boolean = false) {
        val doc = _uiState.value.activeDocument ?: return
        val from = startPage.coerceIn(1, doc.pageCount)
        val to = endPage.coerceIn(from, doc.pageCount)

        batchTranslationJob?.cancel()
        batchTranslationJob = viewModelScope.launch {
            val totalCount = (to - from) + 1
            var completed = 0
            _uiState.update {
                it.copy(
                    batchError = null,
                    batchProgress = BatchTranslationProgress(
                        startPage = from,
                        endPage = to,
                        currentPage = from,
                        completedInBatch = 0,
                        totalInBatch = totalCount
                    )
                )
            }

            try {
                for (pageNum in from..to) {
                    _uiState.update {
                        it.copy(
                            batchProgress = it.batchProgress?.copy(
                                currentPage = pageNum,
                                completedInBatch = completed
                            )
                        )
                    }

                    val existing = historyRepository.getCachedPage(doc.id, pageNum)
                    if (existing != null && !overwriteExisting) {
                        completed++
                        continue
                    }

                    val bitmap = pdfManager.renderPageForTranslation(doc.localFilePath, pageNum)
                    val sectionHint = if (doc.isBundledTreatise) {
                        TreatiseCatalog.findSectionForPage(pageNum)?.let {
                            "${it.titleFr} (${it.arabicTitle})"
                        }
                    } else {
                        null
                    }

                    val translated = translationRepo.translatePageOnce(
                        pageBitmap = bitmap,
                        pageNumber = pageNum,
                        totalPages = doc.pageCount,
                        documentTitle = doc.title,
                        sectionHint = sectionHint
                    )

                    historyRepository.saveTranslation(
                        document = doc,
                        pageNumber = pageNum,
                        frenchTitle = TranslationRepository.extractTitle(translated, pageNum),
                        frenchMarkdown = translated,
                        summaryFr = TranslationRepository.extractSummary(translated),
                        isBatchTranslation = true
                    )
                    completed++
                }

                _uiState.update {
                    it.copy(batchProgress = null, batchError = null)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AlFulukTranslate", "Batch translation timed out", e)
                _uiState.update {
                    it.copy(
                        batchProgress = null,
                        batchError = "Délai dépassé lors de la traduction en lot. Les pages déjà terminées ont été sauvegardées."
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(batchProgress = null) }
                throw e
            } catch (e: Exception) {
                Log.e("AlFulukTranslate", "Batch translation failed", e)
                _uiState.update {
                    it.copy(
                        batchProgress = null,
                        batchError = "Traduction interrompue : ${e.localizedMessage ?: "erreur réseau ou API"}"
                    )
                }
            }
        }
    }

    fun cancelBatchTranslation() {
        batchTranslationJob?.cancel()
        _uiState.update { it.copy(batchProgress = null) }
    }

    fun deleteTranslatedPage(pageNumber: Int) {
        val docId = _uiState.value.activeDocument?.id ?: return
        viewModelScope.launch {
            historyRepository.deleteCachedPage(docId, pageNumber)
        }
    }

    fun toggleCurrentPageFavorite() {
        val doc = _uiState.value.activeDocument ?: return
        val current = currentPageTranslation.value ?: return
        viewModelScope.launch {
            historyRepository.setFavorite(doc.id, current.pageNumber, !current.isFavorite)
        }
    }

    fun toggleFavorite(page: TranslatedPageEntity) {
        viewModelScope.launch {
            historyRepository.setFavorite(page.documentId, page.pageNumber, !page.isFavorite)
        }
    }

    fun addPassageBookmark(
        pageNumber: Int,
        title: String,
        excerpt: String,
        note: String
    ) {
        val doc = _uiState.value.activeDocument ?: return
        viewModelScope.launch {
            historyRepository.addPassageBookmark(
                document = doc,
                pageNumber = pageNumber,
                title = title,
                excerpt = excerpt,
                note = note
            )
        }
    }

    fun addChapterBookmark(section: BookSection, note: String = "") {
        val doc = _uiState.value.activeDocument ?: return
        viewModelScope.launch {
            historyRepository.addChapterBookmark(doc, section, note)
        }
    }

    fun toggleChapterBookmark(section: BookSection) {
        val doc = _uiState.value.activeDocument ?: return
        viewModelScope.launch {
            historyRepository.toggleChapterBookmark(doc, section)
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            historyRepository.deleteBookmark(bookmark)
        }
    }

    fun openBookmark(bookmark: BookmarkEntity) {
        val currentDoc = _uiState.value.activeDocument
        if (currentDoc != null && currentDoc.id == bookmark.documentId) {
            goToPage(bookmark.pageNumber, switchToReader = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDocument = true, documentError = null) }
            try {
                val doc = pdfManager.openSavedLocalPdf(
                    documentId = bookmark.documentId,
                    title = bookmark.documentTitle,
                    localFilePath = bookmark.documentFilePath,
                    isBundledTreatise = bookmark.isBundledTreatise
                )
                activateDocument(doc, initialPage = bookmark.pageNumber)
                _uiState.update { it.copy(currentTab = MainTab.READER) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingDocument = false,
                        documentError = e.localizedMessage ?: "Impossible d’ouvrir ce signet."
                    )
                }
            }
        }
    }

    fun saveHistoryEntryAsFavorite(entry: TranslationHistoryEntryEntity) {
        viewModelScope.launch {
            historyRepository.saveHistoryEntryAsFavorite(entry)
        }
    }

    fun openFavorite(
        favorite: TranslatedPageEntity,
        onOfflineFallback: (TranslatedPageEntity) -> Unit
    ) {
        val currentDoc = _uiState.value.activeDocument
        if (currentDoc != null && currentDoc.id == favorite.documentId) {
            goToPage(favorite.pageNumber, switchToReader = true)
            return
        }
        viewModelScope.launch {
            try {
                val doc = pdfManager.openSavedLocalPdf(
                    documentId = favorite.documentId,
                    title = favorite.documentTitle,
                    localFilePath = favorite.documentFilePath,
                    isBundledTreatise = favorite.isBundledTreatise
                )
                activateDocument(doc, initialPage = favorite.pageNumber)
                _uiState.update { it.copy(currentTab = MainTab.READER) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onOfflineFallback(favorite)
            }
        }
    }

    fun openHistoryEntry(entry: TranslationHistoryEntryEntity) {
        val currentDoc = _uiState.value.activeDocument
        if (currentDoc != null && currentDoc.id == entry.documentId) {
            goToPage(entry.pageNumber, switchToReader = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDocument = true, documentError = null) }
            try {
                val doc = pdfManager.openSavedLocalPdf(
                    documentId = entry.documentId,
                    title = entry.documentTitle,
                    localFilePath = entry.documentFilePath,
                    isBundledTreatise = entry.isBundledTreatise
                )
                activateDocument(doc, initialPage = entry.pageNumber)
                _uiState.update { it.copy(currentTab = MainTab.READER) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingDocument = false,
                        documentError = e.localizedMessage ?: "Impossible d’ouvrir cet élément de l’historique."
                    )
                }
            }
        }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteHistoryEntry(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepository.clearAllHistory()
        }
    }

    fun resolvePagesForExport(
        scope: ExportScope,
        customStart: Int,
        customEnd: Int,
        selectedSectionIds: Set<String>
    ): List<TranslatedPageEntity> {
        val all = _translatedPages.value.sortedBy { it.pageNumber }
        val activePage = _uiState.value.currentPage
        return when (scope) {
            ExportScope.CURRENT_PAGE -> all.filter { it.pageNumber == activePage }
            ExportScope.CUSTOM_RANGE -> {
                val from = minOf(customStart, customEnd)
                val to = maxOf(customStart, customEnd)
                all.filter { it.pageNumber in from..to }
            }
            ExportScope.SELECTED_CHAPTER -> {
                val pageSet = TreatiseCatalog.resolvePageNumbersForSections(selectedSectionIds)
                all.filter { it.pageNumber in pageSet }
            }
            ExportScope.ALL_TRANSLATED -> all
        }
    }

    fun translateMissingPagesForSections(selectedSectionIds: Set<String>) {
        val sections = TreatiseCatalog.findSectionsByIds(selectedSectionIds)
        if (sections.isEmpty()) return
        val minPage = sections.minOf { it.startPdfPage }
        val maxPage = sections.maxOf { it.endPdfPage }
        val allowedPages = TreatiseCatalog.resolvePageNumbersForSections(selectedSectionIds)
        val doc = _uiState.value.activeDocument ?: return

        batchTranslationJob?.cancel()
        batchTranslationJob = viewModelScope.launch {
            val missingPages = allowedPages
                .filter { p -> p in 1..doc.pageCount && historyRepository.getCachedPage(doc.id, p) == null }
                .sorted()
            if (missingPages.isEmpty()) return@launch
            var completed = 0
            _uiState.update {
                it.copy(
                    batchError = null,
                    batchProgress = BatchTranslationProgress(
                        startPage = minPage,
                        endPage = maxPage,
                        currentPage = missingPages.first(),
                        completedInBatch = 0,
                        totalInBatch = missingPages.size
                    )
                )
            }
            try {
                for (pageNum in missingPages) {
                    _uiState.update {
                        it.copy(
                            batchProgress = it.batchProgress?.copy(
                                currentPage = pageNum,
                                completedInBatch = completed
                            )
                        )
                    }
                    val bitmap = pdfManager.renderPageForTranslation(doc.localFilePath, pageNum)
                    val sectionHint = TreatiseCatalog.findSectionForPage(pageNum)?.let {
                        "${it.titleFr} (${it.arabicTitle})"
                    }
                    val translated = translationRepo.translatePageOnce(
                        pageBitmap = bitmap,
                        pageNumber = pageNum,
                        totalPages = doc.pageCount,
                        documentTitle = doc.title,
                        sectionHint = sectionHint
                    )
                    historyRepository.saveTranslation(
                        document = doc,
                        pageNumber = pageNum,
                        frenchTitle = TranslationRepository.extractTitle(translated, pageNum),
                        frenchMarkdown = translated,
                        summaryFr = TranslationRepository.extractSummary(translated),
                        isBatchTranslation = true
                    )
                    completed++
                }
                _uiState.update { it.copy(batchProgress = null, batchError = null) }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(
                        batchProgress = null,
                        batchError = "Délai dépassé lors de la traduction des chapitres. Les pages terminées ont été sauvegardées."
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(batchProgress = null) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        batchProgress = null,
                        batchError = "Traduction interrompue : ${e.localizedMessage ?: "erreur réseau ou API"}"
                    )
                }
            }
        }
    }

    fun exportToUri(uri: Uri, options: PdfExportOptions) {
        viewModelScope.launch {
            _uiState.update { it.copy(exportState = ExportUiState.Exporting) }
            try {
                val result = pdfExporter.exportToUri(uri, options)
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Success(
                            message = "PDF enregistré (${result.exportedPdfPages} pages générées à partir de ${result.translatedSourcePages} page(s) traduite(s)).",
                            result = result
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Error(
                            e.localizedMessage ?: "Échec de l’exportation PDF."
                        )
                    )
                }
            }
        }
    }

    fun exportForShare(
        suggestedName: String,
        options: PdfExportOptions,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(exportState = ExportUiState.Exporting) }
            try {
                val (file, result) = pdfExporter.exportToShareFile(suggestedName, options)
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Success(
                            message = "PDF prêt à être partagé (${result.exportedPdfPages} pages).",
                            result = result
                        )
                    )
                }
                onReady(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Error(
                            e.localizedMessage ?: "Impossible de préparer le partage PDF."
                        )
                    )
                }
            }
        }
    }

    fun clearExportStatus() {
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun clearBatchError() {
        _uiState.update { it.copy(batchError = null) }
    }

    fun toggleArabicAudio() {
        val doc = _uiState.value.activeDocument ?: return
        val targetPage = _uiState.value.currentPage
        val ttsState = arabicTtsController.state.value

        if (ttsState.isSpeaking && ttsState.activePageNumber == targetPage) {
            arabicTtsController.pause()
            return
        }
        if (ttsState.isPaused && ttsState.activePageNumber == targetPage) {
            arabicTtsController.resume()
            return
        }

        if (ttsState.isArabicSupported == false) {
            _arabicAudioError.value = (
                ttsState.errorMessage ?: "Aucune voix arabe n’est disponible sur cet appareil."
                ) to ttsState.isMissingVoiceData
            return
        }

        arabicExtractionJob?.cancel()
        _arabicAudioError.value = null
        arabicExtractionJob = viewModelScope.launch {
            try {
                val cached = historyRepository.getCachedArabicText(doc.id, targetPage)
                val arabicText = if (!cached.isNullOrBlank()) {
                    cached
                } else {
                    _extractingArabicPage.value = targetPage
                    val bitmap = pdfManager.renderPageForTranslation(doc.localFilePath, targetPage)
                    val sectionHint = if (doc.isBundledTreatise) {
                        TreatiseCatalog.findSectionForPage(targetPage)?.let {
                            "${it.titleFr} (${it.arabicTitle})"
                        }
                    } else null
                    val extracted = translationRepo.extractArabicText(
                        pageBitmap = bitmap,
                        pageNumber = targetPage,
                        totalPages = doc.pageCount,
                        documentTitle = doc.title,
                        sectionHint = sectionHint
                    )
                    historyRepository.saveArabicText(doc.id, targetPage, extracted)
                    extracted
                }
                _extractingArabicPage.value = null
                val latestState = _uiState.value
                if (latestState.activeDocument?.id == doc.id && latestState.currentPage == targetPage) {
                    arabicTtsController.speak(targetPage, arabicText)
                }
            } catch (e: TimeoutCancellationException) {
                _extractingArabicPage.value = null
                _arabicAudioError.value = "Délai dépassé lors de la lecture du texte arabe de la page $targetPage." to false
            } catch (e: CancellationException) {
                _extractingArabicPage.value = null
                throw e
            } catch (e: Exception) {
                Log.e("AlFulukAudio", "Failed to prepare Arabic audio for page $targetPage", e)
                _extractingArabicPage.value = null
                _arabicAudioError.value = (
                    e.localizedMessage ?: "Impossible d’extraire le texte arabe pour la lecture audio."
                    ) to false
            }
        }
    }

    fun stopArabicAudio() {
        arabicExtractionJob?.cancel()
        _extractingArabicPage.value = null
        _arabicAudioError.value = null
        arabicTtsController.stop()
    }

    fun setArabicSpeechRate(rate: Float) {
        arabicTtsController.setSpeechRate(rate)
        viewModelScope.launch {
            preferencesRepo.setArabicSpeechRate(rate)
        }
    }

    fun dismissArabicAudioError() {
        _arabicAudioError.value = null
        arabicTtsController.clearError()
    }

    override fun onCleared() {
        super.onCleared()
        arabicTtsController.release()
    }
}

package com.example.data.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val TAG = "ArabicTtsController"

object ArabicSpeechTextHelper {

    fun cleanArabicTextForSpeech(raw: String): String {
        return raw
            .replace("\u0640", "")
            .replace(Regex("[#*_`>|]"), " ")
            .replace(Regex("\\r\\n?"), "\n")
            .lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    fun splitArabicTextForTts(
        rawText: String,
        maxChunkLength: Int = 550
    ): List<String> {
        val cleaned = cleanArabicTextForSpeech(rawText)
        if (cleaned.isBlank()) return emptyList()

        val limit = maxChunkLength.coerceAtLeast(80)
        val segments = mutableListOf<String>()

        for (line in cleaned.lines()) {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue
            if (trimmedLine.length <= limit) {
                segments.add(trimmedLine)
                continue
            }

            // Split long paragraphs on Arabic / standard sentence boundaries
            val sentences = trimmedLine
                .split(Regex("(?<=[.!؟؛۔،])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            val current = StringBuilder()
            for (sentence in sentences) {
                if (sentence.length > limit) {
                    if (current.isNotEmpty()) {
                        segments.add(current.toString().trim())
                        current.clear()
                    }
                    splitByWords(sentence, limit, segments)
                } else if (current.isEmpty()) {
                    current.append(sentence)
                } else if (current.length + 1 + sentence.length <= limit) {
                    current.append(' ').append(sentence)
                } else {
                    segments.add(current.toString().trim())
                    current.clear()
                    current.append(sentence)
                }
            }
            if (current.isNotEmpty()) {
                segments.add(current.toString().trim())
            }
        }
        return segments
    }

    private fun splitByWords(
        text: String,
        limit: Int,
        out: MutableList<String>
    ) {
        val words = text.split(Regex("\\s+"))
        val buffer = StringBuilder()
        for (word in words) {
            if (word.length > limit) {
                if (buffer.isNotEmpty()) {
                    out.add(buffer.toString())
                    buffer.clear()
                }
                var start = 0
                while (start < word.length) {
                    val end = (start + limit).coerceAtMost(word.length)
                    out.add(word.substring(start, end))
                    start = end
                }
            } else if (buffer.isEmpty()) {
                buffer.append(word)
            } else if (buffer.length + 1 + word.length <= limit) {
                buffer.append(' ').append(word)
            } else {
                out.add(buffer.toString())
                buffer.clear()
                buffer.append(word)
            }
        }
        if (buffer.isNotEmpty()) {
            out.add(buffer.toString())
        }
    }
}

data class ArabicTtsEngineState(
    val isInitialized: Boolean = false,
    val isArabicSupported: Boolean? = null,
    val isMissingVoiceData: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val activePageNumber: Int? = null,
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val speechRate: Float = 1.0f,
    val errorMessage: String? = null
)

class ArabicTtsController(context: Context) {

    private val appContext = context.applicationContext
    private val sessionCounter = AtomicLong(0L)
    private var tts: TextToSpeech? = null
    private var activeChunks: List<String> = emptyList()
    private var activePage: Int? = null
    private var currentChunkIdx: Int = 0
    private var pendingSpeakRequest: Pair<Int, String>? = null

    private val _state = MutableStateFlow(ArabicTtsEngineState())
    val state: StateFlow<ArabicTtsEngineState> = _state.asStateFlow()

    init {
        initEngine()
    }

    private fun initEngine() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    Log.e(TAG, "TextToSpeech init failed with status=$status")
                    _state.update {
                        it.copy(
                            isInitialized = false,
                            isArabicSupported = false,
                            errorMessage = "Le moteur de synthèse vocale Android n’est pas disponible sur cet appareil."
                        )
                    }
                    pendingSpeakRequest = null
                    return@TextToSpeech
                }

                val engine = tts ?: return@TextToSpeech
                val selectedLocale = selectBestArabicLocale(engine)
                if (selectedLocale == null) {
                    _state.update {
                        it.copy(
                            isInitialized = true,
                            isArabicSupported = false,
                            isMissingVoiceData = true,
                            errorMessage = "Aucune voix arabe n’est installée dans les paramètres de synthèse vocale."
                        )
                    }
                    pendingSpeakRequest = null
                    return@TextToSpeech
                }

                configureUtteranceListener(engine)
                _state.update {
                    it.copy(
                        isInitialized = true,
                        isArabicSupported = true,
                        isMissingVoiceData = false,
                        errorMessage = null
                    )
                }

                pendingSpeakRequest?.let { (page, text) ->
                    pendingSpeakRequest = null
                    speak(page, text, startChunkIndex = 0)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception creating TextToSpeech", e)
            _state.update {
                it.copy(
                    isInitialized = false,
                    isArabicSupported = false,
                    errorMessage = e.localizedMessage ?: "Impossible d’initialiser la synthèse vocale."
                )
            }
        }
    }

    private fun selectBestArabicLocale(engine: TextToSpeech): Locale? {
        val candidates = listOf(
            Locale.forLanguageTag("ar-SA"),
            Locale.forLanguageTag("ar"),
            Locale.forLanguageTag("ar-EG"),
            Locale.forLanguageTag("ar-OM")
        )
        for (locale in candidates) {
            val availability = engine.setLanguage(locale)
            if (availability != TextToSpeech.LANG_MISSING_DATA &&
                availability != TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                return locale
            }
        }
        return null
    }

    private fun configureUtteranceListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val parsed = parseUtteranceId(utteranceId) ?: return
                if (parsed.first != sessionCounter.get()) return
                val idx = parsed.second
                currentChunkIdx = idx
                _state.update {
                    it.copy(
                        isSpeaking = true,
                        isPaused = false,
                        activePageNumber = activePage,
                        currentChunkIndex = idx,
                        totalChunks = activeChunks.size,
                        errorMessage = null
                    )
                }
            }

            override fun onDone(utteranceId: String?) {
                val parsed = parseUtteranceId(utteranceId) ?: return
                if (parsed.first != sessionCounter.get()) return
                val finishedIdx = parsed.second
                if (finishedIdx + 1 >= activeChunks.size) {
                    _state.update {
                        it.copy(
                            isSpeaking = false,
                            isPaused = false,
                            currentChunkIndex = 0,
                            totalChunks = 0
                        )
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleUtteranceError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleUtteranceError(utteranceId, errorCode)
            }
        })
    }

    private fun handleUtteranceError(utteranceId: String?, errorCode: Int = -1) {
        val parsed = parseUtteranceId(utteranceId)
        if (parsed != null && parsed.first != sessionCounter.get()) return
        Log.e(TAG, "TTS utterance error code=$errorCode id=$utteranceId")
        _state.update {
            it.copy(
                isSpeaking = false,
                isPaused = false,
                errorMessage = "Erreur lors de la lecture vocale arabe (code $errorCode)."
            )
        }
    }

    fun speak(pageNumber: Int, rawArabicText: String, startChunkIndex: Int = 0) {
        val currentState = _state.value
        if (!currentState.isInitialized) {
            pendingSpeakRequest = pageNumber to rawArabicText
            return
        }
        if (currentState.isArabicSupported == false) {
            _state.update {
                it.copy(
                    errorMessage = "Aucune voix arabe n’est installée dans la synthèse vocale Android."
                )
            }
            return
        }

        val engine = tts ?: run {
            initEngine()
            pendingSpeakRequest = pageNumber to rawArabicText
            return
        }

        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(300, 700)
        val chunks = ArabicSpeechTextHelper.splitArabicTextForTts(rawArabicText, maxChunkLength = maxLen)
        if (chunks.isEmpty()) {
            _state.update {
                it.copy(
                    isSpeaking = false,
                    isPaused = false,
                    errorMessage = "Aucun texte arabe lisible sur la page $pageNumber."
                )
            }
            return
        }

        val sessionId = sessionCounter.incrementAndGet()
        activeChunks = chunks
        activePage = pageNumber
        val safeStart = startChunkIndex.coerceIn(0, chunks.lastIndex)
        currentChunkIdx = safeStart

        engine.stop()
        engine.setSpeechRate(_state.value.speechRate)

        _state.update {
            it.copy(
                isSpeaking = true,
                isPaused = false,
                activePageNumber = pageNumber,
                currentChunkIndex = safeStart,
                totalChunks = chunks.size,
                errorMessage = null
            )
        }

        for (i in safeStart until chunks.size) {
            val queueMode = if (i == safeStart) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = buildUtteranceId(sessionId, i)
            engine.speak(chunks[i], queueMode, null, utteranceId)
        }
    }

    fun pause() {
        val current = _state.value
        if (!current.isSpeaking) return
        sessionCounter.incrementAndGet()
        tts?.stop()
        _state.update {
            it.copy(
                isSpeaking = false,
                isPaused = activeChunks.isNotEmpty() && activePage != null
            )
        }
    }

    fun resume() {
        val page = activePage ?: return
        if (activeChunks.isEmpty()) return
        val engine = tts ?: return
        val sessionId = sessionCounter.incrementAndGet()
        val safeStart = currentChunkIdx.coerceIn(0, activeChunks.lastIndex)

        engine.stop()
        engine.setSpeechRate(_state.value.speechRate)

        _state.update {
            it.copy(
                isSpeaking = true,
                isPaused = false,
                activePageNumber = page,
                currentChunkIndex = safeStart,
                totalChunks = activeChunks.size,
                errorMessage = null
            )
        }

        for (i in safeStart until activeChunks.size) {
            val queueMode = if (i == safeStart) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(activeChunks[i], queueMode, null, buildUtteranceId(sessionId, i))
        }
    }

    fun stop() {
        sessionCounter.incrementAndGet()
        pendingSpeakRequest = null
        tts?.stop()
        activeChunks = emptyList()
        currentChunkIdx = 0
        activePage = null
        _state.update {
            it.copy(
                isSpeaking = false,
                isPaused = false,
                activePageNumber = null,
                currentChunkIndex = 0,
                totalChunks = 0,
                errorMessage = null
            )
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 1.5f)
        val wasSpeaking = _state.value.isSpeaking
        _state.update { it.copy(speechRate = clamped) }
        tts?.setSpeechRate(clamped)
        if (wasSpeaking && activeChunks.isNotEmpty() && activePage != null) {
            resume()
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        sessionCounter.incrementAndGet()
        pendingSpeakRequest = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun buildUtteranceId(sessionId: Long, chunkIndex: Int): String =
        "alfuluk_${sessionId}_$chunkIndex"

    private fun parseUtteranceId(id: String?): Pair<Long, Int>? {
        if (id == null || !id.startsWith("alfuluk_")) return null
        val parts = id.split('_')
        if (parts.size != 3) return null
        val session = parts[1].toLongOrNull() ?: return null
        val chunk = parts[2].toIntOrNull() ?: return null
        return session to chunk
    }
}

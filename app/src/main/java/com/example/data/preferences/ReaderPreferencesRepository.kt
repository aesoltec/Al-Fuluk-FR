package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reader_preferences"
)

data class ReaderPreferences(
    val fontSizeScale: Float = DEFAULT_FONT_SCALE,
    val zenSepiaMode: Boolean = false,
    val autoTranslateEnabled: Boolean = true,
    val arabicSpeechRate: Float = DEFAULT_SPEECH_RATE,
    val verifiedSeedVersion: Int = 0
) {
    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.45f
        const val DEFAULT_FONT_SCALE = 1.0f
        const val MIN_SPEECH_RATE = 0.5f
        const val MAX_SPEECH_RATE = 1.5f
        const val DEFAULT_SPEECH_RATE = 1.0f
        val SPEECH_RATE_OPTIONS = listOf(0.5f, 1.0f, 1.5f)
        const val CURRENT_VERIFIED_SEED_VERSION = 5
    }
}

class ReaderPreferencesRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE_SCALE = floatPreferencesKey("font_size_scale")
        val ZEN_SEPIA_MODE = booleanPreferencesKey("zen_sepia_mode")
        val AUTO_TRANSLATE_ENABLED = booleanPreferencesKey("auto_translate_enabled")
        val ARABIC_SPEECH_RATE = floatPreferencesKey("arabic_speech_rate")
        val VERIFIED_SEED_VERSION = intPreferencesKey("verified_seed_version")
    }

    val preferences: Flow<ReaderPreferences> = context.readerDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawScale = prefs[Keys.FONT_SIZE_SCALE] ?: ReaderPreferences.DEFAULT_FONT_SCALE
            val rawSpeechRate = prefs[Keys.ARABIC_SPEECH_RATE] ?: ReaderPreferences.DEFAULT_SPEECH_RATE
            ReaderPreferences(
                fontSizeScale = rawScale.coerceIn(
                    ReaderPreferences.MIN_FONT_SCALE,
                    ReaderPreferences.MAX_FONT_SCALE
                ),
                zenSepiaMode = prefs[Keys.ZEN_SEPIA_MODE] ?: false,
                autoTranslateEnabled = prefs[Keys.AUTO_TRANSLATE_ENABLED] ?: true,
                arabicSpeechRate = rawSpeechRate.coerceIn(
                    ReaderPreferences.MIN_SPEECH_RATE,
                    ReaderPreferences.MAX_SPEECH_RATE
                ),
                verifiedSeedVersion = prefs[Keys.VERIFIED_SEED_VERSION] ?: 0
            )
        }

    suspend fun setFontSizeScale(scale: Float) {
        val clamped = scale.coerceIn(
            ReaderPreferences.MIN_FONT_SCALE,
            ReaderPreferences.MAX_FONT_SCALE
        )
        context.readerDataStore.edit { prefs ->
            prefs[Keys.FONT_SIZE_SCALE] = clamped
        }
    }

    suspend fun setZenSepiaMode(enabled: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.ZEN_SEPIA_MODE] = enabled
        }
    }

    suspend fun setAutoTranslateEnabled(enabled: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.AUTO_TRANSLATE_ENABLED] = enabled
        }
    }

    suspend fun setArabicSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(
            ReaderPreferences.MIN_SPEECH_RATE,
            ReaderPreferences.MAX_SPEECH_RATE
        )
        context.readerDataStore.edit { prefs ->
            prefs[Keys.ARABIC_SPEECH_RATE] = clamped
        }
    }

    suspend fun setVerifiedSeedVersion(version: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.VERIFIED_SEED_VERSION] = version
        }
    }

    suspend fun resetDefaults() {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.FONT_SIZE_SCALE] = ReaderPreferences.DEFAULT_FONT_SCALE
            prefs[Keys.ZEN_SEPIA_MODE] = false
            prefs[Keys.AUTO_TRANSLATE_ENABLED] = true
            prefs[Keys.ARABIC_SPEECH_RATE] = ReaderPreferences.DEFAULT_SPEECH_RATE
        }
    }
}

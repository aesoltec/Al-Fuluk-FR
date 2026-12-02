package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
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
    val zenSepiaMode: Boolean = false
) {
    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.45f
        const val DEFAULT_FONT_SCALE = 1.0f
    }
}

class ReaderPreferencesRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE_SCALE = floatPreferencesKey("font_size_scale")
        val ZEN_SEPIA_MODE = booleanPreferencesKey("zen_sepia_mode")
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
            ReaderPreferences(
                fontSizeScale = rawScale.coerceIn(
                    ReaderPreferences.MIN_FONT_SCALE,
                    ReaderPreferences.MAX_FONT_SCALE
                ),
                zenSepiaMode = prefs[Keys.ZEN_SEPIA_MODE] ?: false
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

    suspend fun resetDefaults() {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.FONT_SIZE_SCALE] = ReaderPreferences.DEFAULT_FONT_SCALE
            prefs[Keys.ZEN_SEPIA_MODE] = false
        }
    }
}

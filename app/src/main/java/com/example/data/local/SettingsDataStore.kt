package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_settings"
)

data class JarvisSettings(
    val voiceResponseEnabled: Boolean = true,
    val continuousListeningEnabled: Boolean = false,
    val speechRate: Float = 1.05f,
    val preferredLanguage: String = "tr-TR",
    val offlineFallbackEnabled: Boolean = true,
    val confirmSensitiveActions: Boolean = true,
    val primaryModelName: String = "gemini-4-hydrogen",
    val customSystemDirective: String = ""
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val VOICE_RESPONSE = booleanPreferencesKey("voice_response_enabled")
        val CONTINUOUS_LISTENING = booleanPreferencesKey("continuous_listening_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val OFFLINE_FALLBACK = booleanPreferencesKey("offline_fallback_enabled")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
        val PRIMARY_MODEL = stringPreferencesKey("primary_model_name")
        val CUSTOM_DIRECTIVE = stringPreferencesKey("custom_system_directive")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            voiceResponseEnabled = prefs[Keys.VOICE_RESPONSE] ?: true,
            continuousListeningEnabled = prefs[Keys.CONTINUOUS_LISTENING] ?: false,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.05f,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "tr-TR",
            offlineFallbackEnabled = prefs[Keys.OFFLINE_FALLBACK] ?: true,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            primaryModelName = prefs[Keys.PRIMARY_MODEL] ?: "gemini-4-hydrogen",
            customSystemDirective = prefs[Keys.CUSTOM_DIRECTIVE] ?: ""
        )
    }

    suspend fun setVoiceResponseEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.VOICE_RESPONSE] = enabled }
    }

    suspend fun setContinuousListeningEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONTINUOUS_LISTENING] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setPreferredLanguage(languageTag: String) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = languageTag }
    }

    suspend fun setOfflineFallbackEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.OFFLINE_FALLBACK] = enabled }
    }

    suspend fun setConfirmSensitiveActions(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = enabled }
    }

    suspend fun setPrimaryModelName(modelName: String) {
        context.jarvisDataStore.edit { it[Keys.PRIMARY_MODEL] = modelName }
    }

    suspend fun setCustomSystemDirective(directive: String) {
        context.jarvisDataStore.edit { it[Keys.CUSTOM_DIRECTIVE] = directive }
    }
}

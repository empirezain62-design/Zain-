package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import com.example.data.model.ThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zs_nexus_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ENCRYPTED_GROQ_API_KEY = stringPreferencesKey("encrypted_groq_api_key")
        val ENCRYPTED_TAVILY_API_KEY = stringPreferencesKey("encrypted_tavily_api_key")
        val ENCRYPTED_GEMINI_API_KEY = stringPreferencesKey("encrypted_gemini_api_key")
        val AUTO_WEB_SEARCH_ENABLED = booleanPreferencesKey("auto_web_search_enabled")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val CUSTOM_MODEL_ID = stringPreferencesKey("custom_model_id")
        val USE_CUSTOM_MODEL = booleanPreferencesKey("use_custom_model")
        val ASSISTANT_LANGUAGE = stringPreferencesKey("assistant_language")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val GLASSMORPHISM_ENABLED = booleanPreferencesKey("glassmorphism_enabled")
        val AUTO_SPEAK_RESPONSES = booleanPreferencesKey("auto_speak_responses")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val SAVE_CHAT_HISTORY = booleanPreferencesKey("save_chat_history")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val encryptedGroqKey = prefs[Keys.ENCRYPTED_GROQ_API_KEY].orEmpty()
        val decryptedGroqKey = if (encryptedGroqKey.isNotEmpty()) CryptoHelper.decrypt(encryptedGroqKey) else ""
        val encryptedTavilyKey = prefs[Keys.ENCRYPTED_TAVILY_API_KEY].orEmpty()
        val decryptedTavilyKey = if (encryptedTavilyKey.isNotEmpty()) CryptoHelper.decrypt(encryptedTavilyKey) else ""
        val encryptedGeminiKey = prefs[Keys.ENCRYPTED_GEMINI_API_KEY].orEmpty()
        val decryptedGeminiKey = if (encryptedGeminiKey.isNotEmpty()) CryptoHelper.decrypt(encryptedGeminiKey) else ""

        AppSettings(
            groqApiKey = decryptedGroqKey,
            tavilyApiKey = decryptedTavilyKey,
            geminiApiKey = decryptedGeminiKey,
            autoWebSearchEnabled = prefs[Keys.AUTO_WEB_SEARCH_ENABLED] ?: true,
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID] ?: GroqModels.defaultModelId,
            customModelId = prefs[Keys.CUSTOM_MODEL_ID].orEmpty(),
            useCustomModel = prefs[Keys.USE_CUSTOM_MODEL] ?: false,
            language = AssistantLanguage.fromId(prefs[Keys.ASSISTANT_LANGUAGE]),
            themePreset = ThemePreset.fromId(prefs[Keys.THEME_PRESET]),
            glassmorphismEnabled = prefs[Keys.GLASSMORPHISM_ENABLED] ?: true,
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK_RESPONSES] ?: false,
            voiceRate = prefs[Keys.VOICE_RATE] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
            saveChatHistory = prefs[Keys.SAVE_CHAT_HISTORY] ?: true
        )
    }

    suspend fun saveGroqApiKey(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            context.dataStore.edit { prefs -> prefs.remove(Keys.ENCRYPTED_GROQ_API_KEY) }
            return true
        }
        val encrypted = CryptoHelper.tryEncrypt(trimmed).getOrNull()?.takeIf { it.isNotEmpty() }
            ?: return false
        context.dataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_GROQ_API_KEY] = encrypted
        }
        return true
    }

    suspend fun saveTavilyApiKey(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            context.dataStore.edit { prefs -> prefs.remove(Keys.ENCRYPTED_TAVILY_API_KEY) }
            return true
        }
        val encrypted = CryptoHelper.tryEncrypt(trimmed).getOrNull()?.takeIf { it.isNotEmpty() }
            ?: return false
        context.dataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_TAVILY_API_KEY] = encrypted
        }
        return true
    }

    suspend fun saveGeminiApiKey(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            context.dataStore.edit { prefs -> prefs.remove(Keys.ENCRYPTED_GEMINI_API_KEY) }
            return true
        }
        val encrypted = CryptoHelper.tryEncrypt(trimmed).getOrNull()?.takeIf { it.isNotEmpty() }
            ?: return false
        context.dataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_GEMINI_API_KEY] = encrypted
        }
        return true
    }

    suspend fun setAutoWebSearchEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_WEB_SEARCH_ENABLED] = enabled
        }
    }

    suspend fun setSelectedModel(modelId: String, useCustom: Boolean = false) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_MODEL_ID] = modelId
            prefs[Keys.USE_CUSTOM_MODEL] = useCustom
        }
    }

    suspend fun saveCustomModelId(customId: String, useCustom: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_MODEL_ID] = customId.trim()
            prefs[Keys.USE_CUSTOM_MODEL] = useCustom
        }
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ASSISTANT_LANGUAGE] = language.id
        }
    }

    suspend fun setThemePreset(preset: ThemePreset) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = preset.id
        }
    }

    suspend fun setGlassmorphismEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GLASSMORPHISM_ENABLED] = enabled
        }
    }

    suspend fun setAutoSpeakResponses(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK_RESPONSES] = enabled
        }
    }

    suspend fun setVoiceRate(rate: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_RATE] = rate.coerceIn(0.6f, 1.6f)
        }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_PITCH] = pitch.coerceIn(0.7f, 1.4f)
        }
    }

    suspend fun setSaveChatHistory(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SAVE_CHAT_HISTORY] = enabled
        }
    }

    suspend fun clearAllSettings() {
        context.dataStore.edit { it.clear() }
    }
}

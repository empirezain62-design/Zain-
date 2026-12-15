package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.SearchSourceCodec
import com.example.data.local.SettingsDataStore
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.ThemePreset
import com.example.data.remote.GeminiImageResult
import com.example.data.remote.GeminiImageService
import com.example.data.remote.GroqApiService
import com.example.data.remote.GroqResult
import com.example.data.remote.SearchSource
import com.example.data.remote.TavilyApiService
import com.example.data.remote.TavilyResult
import kotlinx.coroutines.flow.Flow

class ChatRepository(
    private val chatDao: ChatDao,
    private val settingsDataStore: SettingsDataStore,
    private val groqApiService: GroqApiService,
    private val tavilyApiService: TavilyApiService = TavilyApiService(),
    private val geminiImageService: GeminiImageService = GeminiImageService()
) {
    val conversations: Flow<List<ConversationEntity>> = chatDao.observeConversations()
    val settings: Flow<AppSettings> = settingsDataStore.settingsFlow

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesSnapshot(conversationId: Long): List<MessageEntity> =
        chatDao.getMessagesSnapshot(conversationId)

    suspend fun createConversation(firstPrompt: String): Long {
        val cleanTitle = buildSmartTitle(firstPrompt)
        return chatDao.insertConversation(
            ConversationEntity(title = cleanTitle)
        )
    }

    suspend fun renameConversation(conversationId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            chatDao.renameConversation(conversationId, trimmed)
        }
    }

    suspend fun deleteConversation(conversationId: Long) {
        chatDao.deleteConversation(conversationId)
    }

    suspend fun clearAllChatHistory() {
        chatDao.clearAllConversations()
    }

    suspend fun saveUserMessage(
        conversationId: Long,
        content: String,
        imageDataUri: String?
    ): Long {
        chatDao.touchConversation(conversationId)
        return chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = "user",
                content = content,
                imageDataUri = imageDataUri
            )
        )
    }

    suspend fun saveAssistantMessage(
        conversationId: Long,
        content: String,
        modelId: String,
        isError: Boolean = false,
        sources: List<SearchSource> = emptyList(),
        imageDataUri: String? = null
    ): Long {
        chatDao.touchConversation(conversationId)
        return chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = "assistant",
                content = content,
                imageDataUri = imageDataUri,
                modelId = modelId,
                isError = isError,
                sourcesJson = SearchSourceCodec.encode(sources)
            )
        )
    }

    suspend fun deleteMessage(messageId: Long) {
        chatDao.deleteMessageById(messageId)
    }

    suspend fun requestAiReply(
        settings: AppSettings,
        history: List<MessageEntity>,
        prompt: String,
        imageDataUri: String?,
        memoryContextPrompt: String? = null
    ): GroqResult {
        return groqApiService.sendChatCompletion(
            settings = settings,
            history = history,
            currentUserPrompt = prompt,
            currentImageDataUri = imageDataUri,
            memoryContextPrompt = memoryContextPrompt
        )
    }

    suspend fun testApiConnection(settings: AppSettings): GroqResult {
        return groqApiService.testConnection(settings)
    }

    suspend fun fetchAvailableModels(
        settings: AppSettings,
        forceRefresh: Boolean = false
    ): Result<List<String>> {
        return groqApiService.fetchAvailableModels(settings, forceRefresh)
    }

    suspend fun performWebSearch(apiKey: String, query: String): TavilyResult {
        return tavilyApiService.search(apiKey, query)
    }

    suspend fun generateImageWithGemini(
        apiKey: String,
        prompt: String,
        referenceImageDataUri: String? = null
    ): GeminiImageResult {
        return geminiImageService.generateImage(
            apiKey = apiKey,
            prompt = prompt,
            referenceImageDataUri = referenceImageDataUri
        )
    }

    fun clearTavilyQuotaAndCache(apiKey: String = "") {
        tavilyApiService.clearQuotaAndCacheForKey(apiKey)
    }

    // Settings updates
    suspend fun saveGroqApiKey(key: String): Boolean = settingsDataStore.saveGroqApiKey(key)
    suspend fun saveTavilyApiKey(key: String): Boolean = settingsDataStore.saveTavilyApiKey(key)
    suspend fun saveGeminiApiKey(key: String): Boolean = settingsDataStore.saveGeminiApiKey(key)
    suspend fun setAutoWebSearchEnabled(enabled: Boolean) = settingsDataStore.setAutoWebSearchEnabled(enabled)
    suspend fun setSelectedModel(modelId: String, useCustom: Boolean = false) =
        settingsDataStore.setSelectedModel(modelId, useCustom)
    suspend fun saveCustomModelId(customId: String, useCustom: Boolean) =
        settingsDataStore.saveCustomModelId(customId, useCustom)
    suspend fun setLanguage(language: AssistantLanguage) = settingsDataStore.setLanguage(language)
    suspend fun setThemePreset(preset: ThemePreset) = settingsDataStore.setThemePreset(preset)
    suspend fun setGlassmorphismEnabled(enabled: Boolean) =
        settingsDataStore.setGlassmorphismEnabled(enabled)
    suspend fun setAutoSpeakResponses(enabled: Boolean) =
        settingsDataStore.setAutoSpeakResponses(enabled)
    suspend fun setVoiceRate(rate: Float) = settingsDataStore.setVoiceRate(rate)
    suspend fun setVoicePitch(pitch: Float) = settingsDataStore.setVoicePitch(pitch)
    suspend fun setSaveChatHistory(enabled: Boolean) = settingsDataStore.setSaveChatHistory(enabled)

    suspend fun clearAllLocalData() {
        chatDao.clearAllConversations()
        settingsDataStore.clearAllSettings()
    }

    private fun buildSmartTitle(prompt: String): String {
        val cleaned = prompt
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return "Visual Analysis"
        return if (cleaned.length <= 36) cleaned else cleaned.take(33).trimEnd() + "..."
    }
}

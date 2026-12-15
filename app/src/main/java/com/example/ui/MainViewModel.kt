package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.healing.DiagnosisReport
import com.example.data.local.AppDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.local.ConfigSnapshotEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.HealingProposalEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.SecretRedactor
import com.example.data.local.ProblemSolutionEntity
import com.example.data.local.SettingsDataStore
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import com.example.data.model.ThemePreset
import com.example.data.remote.GeminiImageResult
import com.example.data.remote.GeminiImageService
import com.example.data.remote.GroqApiService
import com.example.data.remote.GroqResult
import com.example.data.remote.SearchSource
import com.example.data.remote.TavilyApiService
import com.example.data.remote.TavilyResult
import com.example.data.repository.ChatRepository
import com.example.data.repository.ImageEncoder
import com.example.data.repository.MemoryHealingRepository
import com.example.ui.i18n.AppLocalization
import com.example.voice.VoiceController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val message: String) : ConnectionTestState
    data class Failure(val message: String) : ConnectionTestState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ChatRepository
    private val memoryHealingRepository: MemoryHealingRepository
    val voiceController: VoiceController

    init {
        val db = AppDatabase.getInstance(application)
        val settingsDataStore = SettingsDataStore(application)
        val groqApiService = GroqApiService()
        repository = ChatRepository(db.chatDao(), settingsDataStore, groqApiService)
        memoryHealingRepository = MemoryHealingRepository(
            context = application,
            memoryDao = db.memoryDao(),
            settingsDataStore = settingsDataStore,
            groqApiService = groqApiService
        )
        voiceController = VoiceController(application)
    }

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val conversations: StateFlow<List<ConversationEntity>> = repository.conversations.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    private val _ephemeralMessages = MutableStateFlow<List<MessageEntity>>(emptyList())

    val messages: StateFlow<List<MessageEntity>> = combine(
        _activeConversationId,
        settings
    ) { convoId, currentSettings ->
        Pair(convoId, currentSettings.saveChatHistory)
    }.flatMapLatest { (convoId, saveHistory) ->
        if (convoId == null || !saveHistory) {
            _ephemeralMessages
        } else {
            repository.observeMessages(convoId)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingImageDataUri = MutableStateFlow<String?>(null)
    val pendingImageDataUri: StateFlow<String?> = _pendingImageDataUri.asStateFlow()

    private val _pendingMediaIsVideo = MutableStateFlow(false)
    val pendingMediaIsVideo: StateFlow<Boolean> = _pendingMediaIsVideo.asStateFlow()

    private val _pendingVideoDurationMs = MutableStateFlow<Long?>(null)
    val pendingVideoDurationMs: StateFlow<Long?> = _pendingVideoDurationMs.asStateFlow()

    private val _isEncodingImage = MutableStateFlow(false)
    val isEncodingImage: StateFlow<Boolean> = _isEncodingImage.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _visionWarning = MutableStateFlow<String?>(null)
    val visionWarning: StateFlow<String?> = _visionWarning.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _availableModels = MutableStateFlow<List<String>>(emptyList())
    val availableModels: StateFlow<List<String>> = _availableModels.asStateFlow()

    private val _isFetchingModels = MutableStateFlow(false)
    val isFetchingModels: StateFlow<Boolean> = _isFetchingModels.asStateFlow()

    private val _modelsFetchError = MutableStateFlow<String?>(null)
    val modelsFetchError: StateFlow<String?> = _modelsFetchError.asStateFlow()

    private val _suggestedReplacementModel = MutableStateFlow<String?>(null)
    val suggestedReplacementModel: StateFlow<String?> = _suggestedReplacementModel.asStateFlow()

    private val _isSearchingWeb = MutableStateFlow(false)
    val isSearchingWeb: StateFlow<Boolean> = _isSearchingWeb.asStateFlow()

    private val _manualWebSearchRequested = MutableStateFlow(false)
    val manualWebSearchRequested: StateFlow<Boolean> = _manualWebSearchRequested.asStateFlow()

    private val _isImageGenMode = MutableStateFlow(false)
    val isImageGenMode: StateFlow<Boolean> = _isImageGenMode.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _messageSourcesMap = MutableStateFlow<Map<Long, List<SearchSource>>>(emptyMap())
    val messageSourcesMap: StateFlow<Map<Long, List<SearchSource>>> = _messageSourcesMap.asStateFlow()

    fun toggleManualWebSearch() {
        _manualWebSearchRequested.value = !_manualWebSearchRequested.value
    }

    fun toggleImageGenMode() {
        _isImageGenMode.value = !_isImageGenMode.value
    }

    fun saveTavilyApiKey(apiKey: String) {
        viewModelScope.launch {
            val trimmed = apiKey.trim()
            val saved = repository.saveTavilyApiKey(trimmed)
            if (!saved) {
                _statusBanner.value = "Unable to encrypt Tavily API key on this device's Keystore."
                return@launch
            }
            repository.clearTavilyQuotaAndCache(trimmed)
            _statusBanner.value = if (trimmed.isEmpty()) {
                "Tavily API key removed."
            } else {
                "Tavily API key saved securely."
            }
        }
    }

    fun saveGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            val trimmed = apiKey.trim()
            val saved = repository.saveGeminiApiKey(trimmed)
            if (!saved) {
                _statusBanner.value = "Unable to encrypt Gemini API key on this device's Keystore."
                return@launch
            }
            _statusBanner.value = if (trimmed.isEmpty()) {
                "Gemini API key removed."
            } else {
                "Gemini API key saved securely."
            }
        }
    }

    fun setAutoWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoWebSearchEnabled(enabled)
        }
    }

    fun notifyApiKeyRequired() {
        val strings = AppLocalization.forLanguage(settings.value.language)
        _statusBanner.value = strings.apiKeyRequiredBanner
    }

    val memories: StateFlow<List<MemoryEntryEntity>> = memoryHealingRepository.memories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val problemSolutions: StateFlow<List<ProblemSolutionEntity>> = memoryHealingRepository.problemSolutions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val diagnosticLogs: StateFlow<List<DiagnosticLogEntity>> = memoryHealingRepository.diagnosticLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val healingProposals: StateFlow<List<HealingProposalEntity>> = memoryHealingRepository.healingProposals.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val configSnapshots: StateFlow<List<ConfigSnapshotEntity>> = memoryHealingRepository.configSnapshots.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val auditLogs: StateFlow<List<AuditLogEntity>> = memoryHealingRepository.auditLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _latestDiagnosisReport = MutableStateFlow<DiagnosisReport?>(null)
    val latestDiagnosisReport: StateFlow<DiagnosisReport?> = _latestDiagnosisReport.asStateFlow()

    private val _isRunningDiagnosis = MutableStateFlow(false)
    val isRunningDiagnosis: StateFlow<Boolean> = _isRunningDiagnosis.asStateFlow()

    val isListening: StateFlow<Boolean> = voiceController.isListening
    val partialTranscript: StateFlow<String> = voiceController.partialTranscript
    val rmsLevel: StateFlow<Float> = voiceController.rmsLevel
    val speakingMessageId: StateFlow<Long?> = voiceController.speakingMessageId

    fun updateComposerText(text: String) {
        _composerText.value = text
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun dismissVisionWarning() {
        _visionWarning.value = null
    }

    fun startNewConversation() {
        voiceController.stopSpeaking()
        _activeConversationId.value = null
        _ephemeralMessages.value = emptyList()
        _pendingImageDataUri.value = null
        _pendingMediaIsVideo.value = false
        _pendingVideoDurationMs.value = null
        _visionWarning.value = null
        _suggestedReplacementModel.value = null
        _manualWebSearchRequested.value = false
        _isImageGenMode.value = false
        _isGeneratingImage.value = false
    }

    fun selectConversation(conversationId: Long) {
        voiceController.stopSpeaking()
        _activeConversationId.value = conversationId
        _ephemeralMessages.value = emptyList()
        _visionWarning.value = null
        _suggestedReplacementModel.value = null
    }

    fun renameConversation(conversationId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameConversation(conversationId, newTitle)
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
        }
    }

    fun clearAllChatHistory() {
        viewModelScope.launch {
            voiceController.stopSpeaking()
            repository.clearAllChatHistory()
            _activeConversationId.value = null
            _ephemeralMessages.value = emptyList()
            _messageSourcesMap.value = emptyMap()
            _suggestedReplacementModel.value = null
            _statusBanner.value = "All chat history cleared."
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            voiceController.stopSpeaking()
            repository.clearAllLocalData()
            repository.clearTavilyQuotaAndCache()
            _activeConversationId.value = null
            _ephemeralMessages.value = emptyList()
            _pendingImageDataUri.value = null
            _pendingMediaIsVideo.value = false
            _pendingVideoDurationMs.value = null
            _visionWarning.value = null
            _availableModels.value = emptyList()
            _modelsFetchError.value = null
            _messageSourcesMap.value = emptyMap()
            _manualWebSearchRequested.value = false
            _isSearchingWeb.value = false
            _isImageGenMode.value = false
            _isGeneratingImage.value = false
            _suggestedReplacementModel.value = null
            _latestDiagnosisReport.value = null
            _connectionTestState.value = ConnectionTestState.Idle
            _statusBanner.value = "All local chats, preferences, and API credentials cleared."
        }
    }

    fun attachImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isEncodingImage.value = true
            _visionWarning.value = null
            val result = ImageEncoder.encodeMediaUri(context, uri)
            _isEncodingImage.value = false
            result.onSuccess { encoded ->
                _pendingImageDataUri.value = encoded.dataUri
                _pendingMediaIsVideo.value = encoded.isVideo
                _pendingVideoDurationMs.value = encoded.durationMs
                val activeModel = settings.value.activeModelId
                if (!GroqModels.supportsVision(activeModel)) {
                    val mediaTypeLabel = if (encoded.isVideo) "video or image" else "image"
                    _visionWarning.value =
                        "The active model ($activeModel) does not support $mediaTypeLabel understanding. Switch to Qwen 3.8 27B (Vision) to analyze this attachment."
                }
            }.onFailure { err ->
                _statusBanner.value = SecretRedactor.redact(err.localizedMessage ?: "Failed to load selected media.")
            }
        }
    }

    fun removePendingImage() {
        _pendingImageDataUri.value = null
        _pendingMediaIsVideo.value = false
        _pendingVideoDurationMs.value = null
        _visionWarning.value = null
    }

    fun switchToRecommendedVisionModel() {
        viewModelScope.launch {
            repository.setSelectedModel(GroqModels.defaultVisionModelId, useCustom = false)
            _visionWarning.value = null
            _suggestedReplacementModel.value = null
            _statusBanner.value = "Switched to Qwen 3.8 27B (Vision)."
        }
    }

    fun switchToReplacementModel(replacementId: String) {
        viewModelScope.launch {
            val sanitized = GroqModels.sanitizeModelId(replacementId)
            val isCatalogModel = GroqModels.findById(sanitized) != null
            if (isCatalogModel) {
                repository.setSelectedModel(sanitized, useCustom = false)
            } else {
                repository.saveCustomModelId(sanitized, useCustom = true)
            }
            _suggestedReplacementModel.value = null
            _statusBanner.value = "Switched active model to $sanitized."
        }
    }

    fun dismissReplacementSuggestion() {
        _suggestedReplacementModel.value = null
    }

    fun refreshAvailableModels(forceRefresh: Boolean = true) {
        val current = settings.value
        if (!current.isConfigured) {
            _modelsFetchError.value = "Enter your Groq API key in Settings to fetch available models."
            return
        }
        viewModelScope.launch {
            _isFetchingModels.value = true
            _modelsFetchError.value = null
            val res = repository.fetchAvailableModels(current, forceRefresh = forceRefresh)
            _isFetchingModels.value = false
            res.onSuccess { list ->
                _availableModels.value = list
                _modelsFetchError.value = null
            }.onFailure { err ->
                _modelsFetchError.value = SecretRedactor.redact(
                    err.localizedMessage ?: "Unable to fetch available models."
                )
            }
        }
    }

    fun sendMessage(overridePrompt: String? = null, overrideImageUri: String? = null) {
        executeSendMessage(
            overridePrompt = overridePrompt,
            overrideImageUri = overrideImageUri,
            existingUserMessage = null,
            errorMessageToRemove = null
        )
    }

    private fun executeSendMessage(
        overridePrompt: String? = null,
        overrideImageUri: String? = null,
        existingUserMessage: MessageEntity? = null,
        errorMessageToRemove: MessageEntity? = null,
        forceImageGen: Boolean = false
    ) {
        if (_isGenerating.value) return

        val currentSettings = settings.value
        val strings = AppLocalization.forLanguage(currentSettings.language)

        val prompt = (overridePrompt ?: _composerText.value).trim()
        val attachedImage = overrideImageUri ?: _pendingImageDataUri.value

        if (prompt.isEmpty() && attachedImage == null) return

        val attachedIsVideo = _pendingMediaIsVideo.value && overrideImageUri == null
        val useGeminiImageGen = !attachedIsVideo && (
            forceImageGen ||
                _isImageGenMode.value ||
                (currentSettings.isGeminiConfigured && attachedImage == null && GeminiImageService.detectImageGenIntent(prompt))
            )

        if (useGeminiImageGen) {
            if (!currentSettings.isGeminiConfigured) {
                _statusBanner.value = "Please enter your Gemini API key in Settings to generate images."
                return
            }
        } else {
            if (!currentSettings.isConfigured) {
                _statusBanner.value = strings.apiKeyRequiredBanner
                return
            }

            if (attachedImage != null && !GroqModels.supportsVision(currentSettings.activeModelId)) {
                _visionWarning.value =
                    "Media analysis is unavailable for ${currentSettings.activeModelId}. Please switch to a Vision-capable model."
                return
            }
        }

        val effectivePrompt = prompt.ifEmpty {
            if (useGeminiImageGen && attachedImage != null) {
                "Enhance and reimagine this image."
            } else if (attachedIsVideo) {
                "Please analyze this video based on these sequential keyframes."
            } else {
                "Please analyze this image in detail."
            }
        }
        if (overridePrompt == null) {
            _composerText.value = ""
            _pendingImageDataUri.value = null
            _pendingMediaIsVideo.value = false
            _pendingVideoDurationMs.value = null
        }
        _visionWarning.value = null
        _suggestedReplacementModel.value = null
        _isGenerating.value = true
        _isGeneratingImage.value = useGeminiImageGen

        viewModelScope.launch {
            try {
                val saveToDb = currentSettings.saveChatHistory
                val conversationId: Long?
                val historyBeforeSend: List<MessageEntity>

                if (saveToDb) {
                    val activeId = _activeConversationId.value ?: repository.createConversation(effectivePrompt).also {
                        _activeConversationId.value = it
                    }
                    conversationId = activeId
                    if (errorMessageToRemove != null) {
                        repository.deleteMessage(errorMessageToRemove.id)
                    }
                    val snapshot = repository.getMessagesSnapshot(activeId)
                    if (existingUserMessage != null && snapshot.any { it.id == existingUserMessage.id }) {
                        historyBeforeSend = snapshot.filter { it.id != existingUserMessage.id }
                    } else {
                        historyBeforeSend = snapshot
                        repository.saveUserMessage(
                            conversationId = activeId,
                            content = effectivePrompt,
                            imageDataUri = attachedImage
                        )
                    }
                } else {
                    conversationId = null
                    if (errorMessageToRemove != null) {
                        _ephemeralMessages.value = _ephemeralMessages.value.filterNot { it.id == errorMessageToRemove.id }
                    }
                    val snapshot = _ephemeralMessages.value
                    if (existingUserMessage != null && snapshot.any { it.id == existingUserMessage.id }) {
                        historyBeforeSend = snapshot.filter { it.id != existingUserMessage.id }
                    } else {
                        historyBeforeSend = snapshot
                        val userMsg = MessageEntity(
                            id = System.currentTimeMillis(),
                            conversationId = -1L,
                            role = "user",
                            content = effectivePrompt,
                            imageDataUri = attachedImage
                        )
                        _ephemeralMessages.value = historyBeforeSend + userMsg
                    }
                }

                if (useGeminiImageGen) {
                    when (
                        val imgResult = repository.generateImageWithGemini(
                            apiKey = currentSettings.geminiApiKey,
                            prompt = effectivePrompt,
                            referenceImageDataUri = attachedImage
                        )
                    ) {
                        is GeminiImageResult.Success -> {
                            _isImageGenMode.value = false
                            val savedId = if (saveToDb && conversationId != null) {
                                repository.saveAssistantMessage(
                                    conversationId = conversationId,
                                    content = imgResult.caption,
                                    modelId = imgResult.modelUsed,
                                    isError = false,
                                    imageDataUri = imgResult.imageDataUri
                                )
                            } else {
                                val aiMsgId = System.currentTimeMillis() + 1L
                                val aiMsg = MessageEntity(
                                    id = aiMsgId,
                                    conversationId = -1L,
                                    role = "assistant",
                                    content = imgResult.caption,
                                    imageDataUri = imgResult.imageDataUri,
                                    modelId = imgResult.modelUsed,
                                    isError = false
                                )
                                _ephemeralMessages.value = _ephemeralMessages.value + aiMsg
                                aiMsgId
                            }
                            if (currentSettings.autoSpeakResponses && imgResult.caption.isNotBlank()) {
                                voiceController.speak(
                                    messageId = savedId,
                                    rawText = imgResult.caption,
                                    preferredLanguage = currentSettings.language,
                                    rate = currentSettings.voiceRate,
                                    pitch = currentSettings.voicePitch
                                )
                            }
                        }

                        is GeminiImageResult.Error -> {
                            val safeMsg = SecretRedactor.redact(imgResult.message)
                            persistOrShowError(
                                saveToDb = saveToDb,
                                conversationId = conversationId,
                                errorMessage = safeMsg,
                                modelId = GeminiImageService.PRIMARY_IMAGE_MODEL
                            )
                        }
                    }
                    return@launch
                }

                val wantSearch = _manualWebSearchRequested.value ||
                    (currentSettings.autoWebSearchEnabled && TavilyApiService.requiresLiveSearch(effectivePrompt))
                var searchContextPrompt: String? = null
                var resolvedSources: List<SearchSource> = emptyList()

                if (wantSearch) {
                    if (currentSettings.tavilyApiKey.isNotBlank()) {
                        _isSearchingWeb.value = true
                        val searchRes = try {
                            repository.performWebSearch(currentSettings.tavilyApiKey, effectivePrompt)
                        } finally {
                            _isSearchingWeb.value = false
                            _manualWebSearchRequested.value = false
                        }

                        when (searchRes) {
                            is TavilyResult.Success -> {
                                resolvedSources = searchRes.data.results
                                if (resolvedSources.isNotEmpty()) {
                                    searchContextPrompt = buildString {
                                        append("Live Web Search Results for \"$effectivePrompt\":\n")
                                        resolvedSources.forEachIndexed { i, src ->
                                            append("[${i + 1}] ${src.title} (${src.url})\n${src.content}\n\n")
                                        }
                                        append("Use these live search results to provide an up-to-date, accurate answer and cite sources where relevant.")
                                    }
                                }
                            }
                            is TavilyResult.Error -> {
                                if (searchRes.isQuotaExhausted) {
                                    _statusBanner.value = "Tavily search quota reached. Continuing with normal AI chat."
                                } else if (searchRes.isAuthError) {
                                    _statusBanner.value = "Invalid Tavily API key. Check Settings."
                                } else {
                                    _statusBanner.value = SecretRedactor.redact(searchRes.message)
                                }
                            }
                        }
                    } else {
                        if (_manualWebSearchRequested.value) {
                            _statusBanner.value = "Please configure your Tavily API key in Settings to use web search."
                            _manualWebSearchRequested.value = false
                        }
                    }
                }

                val baseMemoryContext = memoryHealingRepository.buildSystemMemoryContext(effectivePrompt)
                val scp = searchContextPrompt.orEmpty()
                val memoryContextPrompt = if (scp.isNotBlank()) {
                    if (baseMemoryContext.isNullOrBlank()) scp else "$baseMemoryContext\n\n$scp"
                } else {
                    baseMemoryContext
                }

                val result = repository.requestAiReply(
                    settings = currentSettings,
                    history = historyBeforeSend,
                    prompt = effectivePrompt,
                    imageDataUri = attachedImage,
                    memoryContextPrompt = memoryContextPrompt
                )

                when (result) {
                    is GroqResult.Success -> {
                        val finalSources = if (result.sources.isNotEmpty()) result.sources else resolvedSources
                        val savedId = if (saveToDb && conversationId != null) {
                            val msgId = repository.saveAssistantMessage(
                                conversationId = conversationId,
                                content = result.reply,
                                modelId = result.modelUsed,
                                isError = false,
                                sources = finalSources
                            )
                            if (finalSources.isNotEmpty()) {
                                _messageSourcesMap.value = _messageSourcesMap.value + (msgId to finalSources)
                            }
                            msgId
                        } else {
                            val aiMsgId = System.currentTimeMillis() + 1L
                            val aiMsg = MessageEntity(
                                id = aiMsgId,
                                conversationId = -1L,
                                role = "assistant",
                                content = result.reply,
                                modelId = result.modelUsed,
                                isError = false,
                                sourcesJson = com.example.data.local.SearchSourceCodec.encode(finalSources)
                            )
                            _ephemeralMessages.value = _ephemeralMessages.value + aiMsg
                            if (finalSources.isNotEmpty()) {
                                _messageSourcesMap.value = _messageSourcesMap.value + (aiMsgId to finalSources)
                            }
                            aiMsgId
                        }

                        memoryHealingRepository.recordApiOutcomeAndDiagnoseIfNeeded(
                            settings = currentSettings,
                            prompt = effectivePrompt,
                            imageDataUri = attachedImage,
                            result = result
                        )
                        memoryHealingRepository.processInteractionMemory(
                            userPrompt = effectivePrompt,
                            assistantReply = result.reply,
                            modelId = result.modelUsed
                        )

                        if (currentSettings.autoSpeakResponses) {
                            voiceController.speak(
                                messageId = savedId,
                                rawText = result.reply,
                                preferredLanguage = currentSettings.language,
                                rate = currentSettings.voiceRate,
                                pitch = currentSettings.voicePitch
                            )
                        }
                    }

                    is GroqResult.VisionUnsupported -> {
                        val errMsg =
                            "Image analysis is unavailable on '${result.modelId}'. Please select Qwen 3.8 27B (Vision) in Settings for image tasks."
                        _visionWarning.value = errMsg
                        persistOrShowError(saveToDb, conversationId, errMsg, currentSettings.activeModelId)
                        val report = memoryHealingRepository.recordApiOutcomeAndDiagnoseIfNeeded(
                            settings = currentSettings,
                            prompt = effectivePrompt,
                            imageDataUri = attachedImage,
                            result = result
                        )
                        _latestDiagnosisReport.value = report
                    }

                    is GroqResult.ModelUnavailable -> {
                        _suggestedReplacementModel.value = result.replacementModelId
                        persistOrShowError(saveToDb, conversationId, result.message, currentSettings.activeModelId)
                        val report = memoryHealingRepository.recordApiOutcomeAndDiagnoseIfNeeded(
                            settings = currentSettings,
                            prompt = effectivePrompt,
                            imageDataUri = attachedImage,
                            result = result
                        )
                        _latestDiagnosisReport.value = report
                    }

                    is GroqResult.Error -> {
                        val safeMsg = SecretRedactor.redact(result.message)
                        persistOrShowError(saveToDb, conversationId, safeMsg, currentSettings.activeModelId)
                        val report = memoryHealingRepository.recordApiOutcomeAndDiagnoseIfNeeded(
                            settings = currentSettings,
                            prompt = effectivePrompt,
                            imageDataUri = attachedImage,
                            result = result
                        )
                        _latestDiagnosisReport.value = report
                    }
                }
            } finally {
                _isGenerating.value = false
                _isGeneratingImage.value = false
                _isSearchingWeb.value = false
                _manualWebSearchRequested.value = false
            }
        }
    }

    private suspend fun persistOrShowError(
        saveToDb: Boolean,
        conversationId: Long?,
        errorMessage: String,
        modelId: String
    ) {
        if (saveToDb && conversationId != null) {
            repository.saveAssistantMessage(
                conversationId = conversationId,
                content = errorMessage,
                modelId = modelId,
                isError = true
            )
        } else {
            val errEntity = MessageEntity(
                id = System.currentTimeMillis() + 1L,
                conversationId = -1L,
                role = "assistant",
                content = errorMessage,
                modelId = modelId,
                isError = true
            )
            _ephemeralMessages.value = _ephemeralMessages.value + errEntity
        }
    }

    fun retryFailedMessage(errorMessage: MessageEntity) {
        if (_isGenerating.value) return
        val currentMessages = messages.value
        val errIndex = currentMessages.indexOfFirst { it.id == errorMessage.id }
        val precedingUserMessage = if (errIndex > 0) {
            currentMessages.subList(0, errIndex).lastOrNull { it.role == "user" }
        } else {
            currentMessages.lastOrNull { it.role == "user" }
        }
        if (precedingUserMessage != null) {
            val hasLaterTurns = errIndex in 0 until currentMessages.lastIndex &&
                currentMessages.subList(errIndex + 1, currentMessages.size).any { !it.isError }
            val wasGeminiError = errorMessage.modelId?.contains("gemini", ignoreCase = true) == true
            executeSendMessage(
                overridePrompt = precedingUserMessage.content,
                overrideImageUri = precedingUserMessage.imageDataUri,
                existingUserMessage = if (hasLaterTurns) null else precedingUserMessage,
                errorMessageToRemove = errorMessage,
                forceImageGen = wasGeminiError
            )
        }
    }

    // Voice controls
    fun toggleVoiceInput() {
        if (voiceController.isListening.value) {
            voiceController.stopListening()
            return
        }
        val lang = settings.value.language
        val strings = AppLocalization.forLanguage(lang)
        voiceController.startListening(
            language = lang,
            unavailableMessage = strings.speechUnavailableMessage,
            onFinalResult = { spokenText ->
                val existing = _composerText.value.trim()
                _composerText.value = if (existing.isEmpty()) spokenText else "$existing $spokenText"
            },
            onError = { errorMsg ->
                _statusBanner.value = errorMsg
            }
        )
    }

    fun toggleSpeakMessage(message: MessageEntity) {
        if (voiceController.speakingMessageId.value == message.id) {
            voiceController.stopSpeaking()
        } else {
            val s = settings.value
            voiceController.speak(
                messageId = message.id,
                rawText = message.content,
                preferredLanguage = s.language,
                rate = s.voiceRate,
                pitch = s.voicePitch
            )
        }
    }

    fun testVoiceSample() {
        val s = settings.value
        val sample = when (s.language) {
            AssistantLanguage.URDU -> "السلام علیکم، میں زیڈ ایس نیکسس اے آئی ہوں۔"
            AssistantLanguage.ROMAN_URDU -> "Assalam o Alaikum, main ZS Nexus AI hoon, ZS Empire ka smart mind."
            AssistantLanguage.ENGLISH -> "Hello, I am ZS Nexus AI, a smart mind by ZS Empire."
        }
        voiceController.speak(
            messageId = -999L,
            rawText = sample,
            preferredLanguage = s.language,
            rate = s.voiceRate,
            pitch = s.voicePitch
        )
    }

    // Settings persistence actions
    fun saveGroqApiKey(key: String) {
        viewModelScope.launch {
            val saved = repository.saveGroqApiKey(key)
            if (!saved) {
                _statusBanner.value = "Unable to encrypt Groq API key on this device's Keystore."
                return@launch
            }
            _connectionTestState.value = ConnectionTestState.Idle
            val strings = AppLocalization.forLanguage(settings.value.language)
            if (key.trim().isNotEmpty()) {
                _statusBanner.value = strings.apiKeySavedBanner
            }
        }
    }

    fun removeGroqApiKey() {
        viewModelScope.launch {
            repository.saveGroqApiKey("")
            _availableModels.value = emptyList()
            _modelsFetchError.value = null
            _connectionTestState.value = ConnectionTestState.Idle
            val strings = AppLocalization.forLanguage(settings.value.language)
            _statusBanner.value = strings.apiKeyRemovedBanner
        }
    }

    fun testConnection(apiKeyOverride: String? = null) {
        viewModelScope.launch {
            _connectionTestState.value = ConnectionTestState.Testing
            val base = settings.value
            val effective = base.copy(
                groqApiKey = apiKeyOverride?.trim() ?: base.groqApiKey
            )
            when (val res = repository.testApiConnection(effective)) {
                is GroqResult.Success -> {
                    _connectionTestState.value = ConnectionTestState.Success(
                        "Connected to ${res.modelUsed}"
                    )
                    refreshAvailableModels(forceRefresh = true)
                }
                is GroqResult.VisionUnsupported -> {
                    _connectionTestState.value = ConnectionTestState.Failure("Model does not support this request.")
                }
                is GroqResult.ModelUnavailable -> {
                    _suggestedReplacementModel.value = res.replacementModelId
                    _connectionTestState.value = ConnectionTestState.Failure(SecretRedactor.redact(res.message))
                    refreshAvailableModels(forceRefresh = true)
                }
                is GroqResult.Error -> {
                    _connectionTestState.value = ConnectionTestState.Failure(SecretRedactor.redact(res.message))
                }
            }
        }
    }

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            val sanitized = GroqModels.sanitizeModelId(modelId)
            repository.setSelectedModel(sanitized, useCustom = false)
            _suggestedReplacementModel.value = null
            if (_pendingImageDataUri.value != null && GroqModels.supportsVision(sanitized)) {
                _visionWarning.value = null
            }
        }
    }

    fun saveCustomModel(customId: String, useCustom: Boolean) {
        viewModelScope.launch {
            val trimmed = customId.trim()
            if (useCustom && trimmed.isEmpty()) {
                repository.saveCustomModelId("", useCustom = false)
                _statusBanner.value = "Enter a valid Groq model ID before enabling Custom Model."
            } else {
                val value = if (trimmed.isEmpty()) "" else GroqModels.sanitizeModelId(trimmed)
                repository.saveCustomModelId(value, useCustom)
            }
            _suggestedReplacementModel.value = null
        }
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun setThemePreset(preset: ThemePreset) {
        viewModelScope.launch { repository.setThemePreset(preset) }
    }

    fun setGlassmorphismEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setGlassmorphismEnabled(enabled) }
    }

    fun setAutoSpeakResponses(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSpeakResponses(enabled) }
    }

    fun setVoiceRate(rate: Float) {
        viewModelScope.launch { repository.setVoiceRate(rate) }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch { repository.setVoicePitch(pitch) }
    }

    fun setSaveChatHistory(enabled: Boolean) {
        viewModelScope.launch { repository.setSaveChatHistory(enabled) }
    }

    // --- Self-Diagnosis, Self-Healing & Persistent Memory Controls ---
    fun runSelfDiagnosis(reportedIssue: String = "") {
        if (_isRunningDiagnosis.value) return
        viewModelScope.launch {
            _isRunningDiagnosis.value = true
            val report = memoryHealingRepository.runDiagnosisAndRegisterProposal(
                reportedIssue = reportedIssue,
                settings = settings.value,
                pendingImageDataUri = _pendingImageDataUri.value
            )
            _latestDiagnosisReport.value = report
            _isRunningDiagnosis.value = false
        }
    }

    fun dismissDiagnosisReport() {
        _latestDiagnosisReport.value = null
    }

    fun approveAndApplyProposal(proposalId: Long) {
        viewModelScope.launch {
            val res = memoryHealingRepository.approveAndApplyProposal(proposalId, verifyLiveEndpoint = true)
            _statusBanner.value = res.message
            if (res.success) {
                _suggestedReplacementModel.value = null
                _visionWarning.value = null
                refreshAvailableModels(forceRefresh = true)
            }
        }
    }

    fun rejectProposal(proposalId: Long) {
        viewModelScope.launch {
            if (memoryHealingRepository.rejectProposal(proposalId)) {
                _statusBanner.value = "Proposed modification rejected."
            }
        }
    }

    fun createManualBackup(reason: String = "Manual user checkpoint") {
        viewModelScope.launch {
            val id = memoryHealingRepository.createManualBackup(settings.value, reason)
            _statusBanner.value = "Backup snapshot #$id saved securely."
        }
    }

    fun rollbackToSnapshot(snapshotId: Long) {
        viewModelScope.launch {
            val res = memoryHealingRepository.rollbackToSnapshot(snapshotId)
            _statusBanner.value = res.message
        }
    }

    fun saveOrUpdateMemory(
        id: Long?,
        category: String,
        title: String,
        content: String,
        tags: String,
        isPinned: Boolean
    ) {
        viewModelScope.launch {
            memoryHealingRepository.saveOrUpdateMemory(id, category, title, content, tags, isPinned)
            _statusBanner.value = if (id == null) "Memory saved." else "Memory updated."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryHealingRepository.deleteMemory(id)
            _statusBanner.value = "Memory deleted."
        }
    }

    fun updateProblemSolution(solution: ProblemSolutionEntity) {
        viewModelScope.launch {
            memoryHealingRepository.updateProblemSolution(solution)
            _statusBanner.value = "Solution record updated."
        }
    }

    fun verifyProblemSolution(solution: ProblemSolutionEntity) {
        viewModelScope.launch {
            val passed = memoryHealingRepository.verifyProblemSolution(solution, settings.value)
            _statusBanner.value = if (passed) {
                "Solution verified against live configuration."
            } else {
                "Verification check failed; solution kept unverified."
            }
        }
    }

    fun deleteProblemSolution(id: Long) {
        viewModelScope.launch {
            memoryHealingRepository.deleteProblemSolution(id)
            _statusBanner.value = "Saved solution removed."
        }
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch {
            memoryHealingRepository.clearDiagnosticLogs()
            _statusBanner.value = "Diagnostic logs cleared."
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }
}

package com.example.data.remote

import com.example.data.local.MessageEntity
import com.example.data.local.SecretRedactor
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface GroqResult {
    data class Success(
        val reply: String,
        val modelUsed: String,
        val sources: List<SearchSource> = emptyList()
    ) : GroqResult

    data class VisionUnsupported(val modelId: String) : GroqResult
    data class ModelUnavailable(
        val requestedModelId: String,
        val replacementModelId: String?,
        val message: String
    ) : GroqResult

    data class Error(val message: String, val isAuthError: Boolean = false) : GroqResult
}

class GroqApiService(
    private val baseUrl: String = GROQ_BASE_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val cachedModelsByKey = ConcurrentHashMap<String, List<String>>()

    private val chatCompletionsUrl: String
        get() = "${baseUrl.trimEnd('/')}/chat/completions"

    private val modelsUrl: String
        get() = "${baseUrl.trimEnd('/')}/models"

    suspend fun fetchAvailableModels(
        settings: AppSettings,
        forceRefresh: Boolean = false
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val apiKey = settings.groqApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Groq API key is not configured."))
        }

        if (!forceRefresh) {
            cachedModelsByKey[apiKey]?.let { cached ->
                if (cached.isNotEmpty()) return@withContext Result.success(cached)
            }
        }

        try {
            val request = Request.Builder()
                .url(modelsUrl)
                .get()
                .header("Accept", "application/json")
                .header("Authorization", "Bearer $apiKey")
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detailed = extractApiError(rawBody, response.code)
                    val msg = when (response.code) {
                        401, 403 -> "Unauthorized (${response.code}): Invalid Groq API key. $detailed"
                        404 -> "Models endpoint not found (404): $detailed"
                        429 -> "Rate limit reached (429): $detailed"
                        in 500..599 -> "Groq server error (${response.code}): $detailed"
                        else -> "Failed to fetch models (${response.code}): $detailed"
                    }
                    return@withContext Result.failure(ApiHttpException(response.code, SecretRedactor.redact(msg)))
                }

                val list = parseModelIdsFromResponse(rawBody)
                if (list.isNotEmpty()) {
                    cachedModelsByKey[apiKey] = list
                }
                Result.success(list)
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(IOException("Network timeout while fetching Groq models: ${e.localizedMessage ?: "Timed out"}", e))
        } catch (e: UnknownHostException) {
            Result.failure(IOException("Unable to reach api.groq.com. Check your internet connection.", e))
        } catch (e: JSONException) {
            Result.failure(IOException("Invalid response received from Groq models endpoint.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendChatCompletion(
        settings: AppSettings,
        history: List<MessageEntity>,
        currentUserPrompt: String,
        currentImageDataUri: String?,
        memoryContextPrompt: String? = null
    ): GroqResult = withContext(Dispatchers.IO) {
        val modelId = GroqModels.sanitizeModelId(settings.activeModelId)
        val hasImage = !currentImageDataUri.isNullOrBlank()

        if (hasImage && !GroqModels.supportsVision(modelId)) {
            return@withContext GroqResult.VisionUnsupported(modelId)
        }

        val apiKey = settings.groqApiKey.trim()
        if (apiKey.isBlank()) {
            return@withContext GroqResult.Error(
                "Please enter your Groq API key in Settings before sending messages.",
                isAuthError = true
            )
        }

        val safePrompt = currentUserPrompt.trim().ifBlank {
            if (hasImage) "Please analyze this image in detail." else ""
        }
        if (safePrompt.isEmpty()) {
            return@withContext GroqResult.Error("Please enter a message or attach an image.")
        }

        // Guard against single prompts that exceed the active model's context window
        val knownModel = GroqModels.findById(modelId)
        val contextLimit = knownModel?.contextWindowTokens ?: 8192
        val systemPromptEstimate = estimateTokens(buildSystemPrompt(settings.language, safePrompt, memoryContextPrompt))
        val promptTokensEstimate = estimateTokens(safePrompt)
        if (systemPromptEstimate + promptTokensEstimate + 512 > contextLimit) {
            return@withContext GroqResult.Error(
                "This message is too long for '$modelId' (${contextLimit / 1024}K token window). Please shorten your prompt or switch to GPT-OSS 120B (128K context) in Settings."
            )
        }

        // Verify selected model exists via GET /openai/v1/models before sending chat completions
        val modelsResult = fetchAvailableModels(settings, forceRefresh = false)
        if (modelsResult.isFailure) {
            val err = modelsResult.exceptionOrNull()
            if (err is ApiHttpException && (err.statusCode == 401 || err.statusCode == 403)) {
                return@withContext GroqResult.Error(SecretRedactor.redact(err.message ?: "Unauthorized (401)"), isAuthError = true)
            }
            if (err is SocketTimeoutException || err?.cause is SocketTimeoutException) {
                return@withContext GroqResult.Error("Network timeout while verifying models with Groq. Please try again.")
            }
            if (err is UnknownHostException || err?.cause is UnknownHostException) {
                return@withContext GroqResult.Error("Network error: Unable to reach api.groq.com. Check your internet connection.")
            }
        } else {
            val availableModels = modelsResult.getOrNull().orEmpty()
            if (availableModels.isNotEmpty() && availableModels.none { it.equals(modelId, ignoreCase = true) }) {
                val replacement = pickAvailableReplacement(modelId, availableModels)
                val replacementNote = if (replacement != null) {
                    " Recommended active replacement: '$replacement'."
                } else {
                    " Available active models include: ${availableModels.take(5).joinToString(", ")}."
                }
                return@withContext GroqResult.ModelUnavailable(
                    requestedModelId = modelId,
                    replacementModelId = replacement,
                    message = "Model '$modelId' is deprecated or unavailable on your Groq account (not listed by GET /openai/v1/models).$replacementNote"
                )
            }
        }

        try {
            val payload = buildRequestPayload(
                modelId = modelId,
                language = settings.language,
                history = history,
                currentUserPrompt = safePrompt,
                currentImageDataUri = currentImageDataUri,
                memoryContextPrompt = memoryContextPrompt
            )

            val request = Request.Builder()
                .url(chatCompletionsUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer $apiKey")
                .build()

            var attempt = 0
            var finalResult: GroqResult? = null
            while (attempt < 2 && finalResult == null) {
                attempt++
                var shouldRetryTransient = false
                client.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()

                    if (!response.isSuccessful) {
                        if ((response.code == 502 || response.code == 503) && attempt == 1) {
                            shouldRetryTransient = true
                            return@use
                        }
                        if (response.code == 404) {
                            cachedModelsByKey.remove(apiKey)
                            val apiDetail = extractApiError(rawBody, response.code)
                            val replacement = GroqModels.recommendedReplacementFor(modelId)
                            val replacementNote = if (replacement != null) {
                                " Recommended replacement: '$replacement'."
                            } else ""
                            finalResult = GroqResult.ModelUnavailable(
                                requestedModelId = modelId,
                                replacementModelId = replacement,
                                message = "Model Not Found (404): '$modelId' — $apiDetail.$replacementNote"
                            )
                            return@use
                        }

                        if (response.code == 401 || response.code == 403) {
                            cachedModelsByKey.remove(apiKey)
                        }

                        val retryAfterNote = if (response.code == 429) {
                            response.header("retry-after")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                " Try again in ${it}s."
                            }.orEmpty()
                        } else ""

                        val parsedError = parseErrorMessage(response.code, rawBody, modelId, hasImage) + retryAfterNote
                        finalResult = if (hasImage && (response.code == 400 || response.code == 422) &&
                            (parsedError.contains("image", ignoreCase = true) ||
                                parsedError.contains("vision", ignoreCase = true) ||
                                parsedError.contains("multimodal", ignoreCase = true))
                        ) {
                            GroqResult.VisionUnsupported(modelId)
                        } else {
                            GroqResult.Error(
                                message = SecretRedactor.redact(parsedError),
                                isAuthError = response.code == 401 || response.code == 403
                            )
                        }
                        return@use
                    }

                    finalResult = parseSuccessCompletion(rawBody, modelId)
                }
                if (shouldRetryTransient) {
                    kotlinx.coroutines.delay(500L)
                }
            }
            finalResult ?: GroqResult.Error("Unable to complete request to Groq API.")
        } catch (e: SocketTimeoutException) {
            GroqResult.Error("Network timeout: Groq API did not respond in time. Please check your connection and try again.")
        } catch (e: UnknownHostException) {
            GroqResult.Error("Network error: Unable to resolve api.groq.com. Check your internet connection.")
        } catch (e: JSONException) {
            GroqResult.Error("Invalid response format received from Groq API. Please retry.")
        } catch (e: IOException) {
            GroqResult.Error("Network error: ${SecretRedactor.redact(e.localizedMessage ?: "Unable to reach Groq API. Check your internet connection.")}")
        } catch (e: Exception) {
            GroqResult.Error("Unexpected error: ${SecretRedactor.redact(e.localizedMessage ?: "Failed to process AI request.")}")
        }
    }

    suspend fun testConnection(settings: AppSettings): GroqResult = withContext(Dispatchers.IO) {
        if (!settings.isConfigured) {
            return@withContext GroqResult.Error(
                "Enter your Groq API key in Settings first.",
                isAuthError = true
            )
        }
        sendChatCompletion(
            settings = settings,
            history = emptyList(),
            currentUserPrompt = "Reply with exactly: Connection verified.",
            currentImageDataUri = null
        )
    }

    private fun parseSuccessCompletion(
        rawBody: String,
        requestedModelId: String,
        sources: List<SearchSource> = emptyList()
    ): GroqResult {
        val json = try {
            JSONObject(rawBody)
        } catch (_: JSONException) {
            return GroqResult.Error("Invalid response format from Groq API. Please check your connection and try again.")
        }
        val choices = json.optJSONArray("choices")
        val firstChoice = choices?.optJSONObject(0)
        val messageObj = firstChoice?.optJSONObject("message")
        var replyText = messageObj?.optString("content")?.takeIf { it != "null" }?.trim().orEmpty()
        if (replyText.isEmpty()) {
            val contentArray = messageObj?.optJSONArray("content")
            if (contentArray != null) {
                replyText = buildString {
                    for (i in 0 until contentArray.length()) {
                        val part = contentArray.optJSONObject(i)
                        val textPart = part?.optString("text")?.takeIf { it != "null" }.orEmpty()
                        if (textPart.isNotBlank()) {
                            if (isNotEmpty()) append('\n')
                            append(textPart.trim())
                        }
                    }
                }.trim()
            }
        }
        val actualModel = json.optString("model", requestedModelId).ifBlank { requestedModelId }

        if (replyText.isEmpty()) {
            val finishReason = firstChoice?.optString("finish_reason").orEmpty()
            return GroqResult.Error(
                "Empty response returned by '$actualModel'${if (finishReason.isNotEmpty()) " (finish_reason: $finishReason)" else ""}. Please try again."
            )
        }
        return GroqResult.Success(reply = replyText, modelUsed = actualModel, sources = sources)
    }

    private fun parseModelIdsFromResponse(rawBody: String): List<String> {
        val json = JSONObject(rawBody)
        val dataArray = json.optJSONArray("data") ?: JSONArray()
        val list = mutableListOf<String>()
        for (i in 0 until dataArray.length()) {
            val item = dataArray.optJSONObject(i)
            val id = item?.optString("id")?.trim()
            if (!id.isNullOrEmpty()) {
                list.add(id)
            }
        }
        return list
    }

    private fun pickAvailableReplacement(requestedId: String, availableModels: List<String>): String? {
        val preferred = GroqModels.recommendedReplacementFor(requestedId)
        if (preferred != null && availableModels.any { it.equals(preferred, ignoreCase = true) }) {
            return availableModels.first { it.equals(preferred, ignoreCase = true) }
        }
        val activeCatalogMatch = GroqModels.catalog
            .map { it.id }
            .firstOrNull { candidate -> availableModels.any { it.equals(candidate, ignoreCase = true) } }
        return activeCatalogMatch ?: availableModels.firstOrNull()
    }

    private fun buildRequestPayload(
        modelId: String,
        language: AssistantLanguage,
        history: List<MessageEntity>,
        currentUserPrompt: String,
        currentImageDataUri: String?,
        memoryContextPrompt: String? = null
    ): JSONObject {
        val messagesArray = JSONArray()
        val visionSupported = GroqModels.supportsVision(modelId)
        val safePrompt = currentUserPrompt.trim().ifBlank { "Please analyze this image in detail." }
        val systemPrompt = buildSystemPrompt(language, safePrompt, memoryContextPrompt)

        messagesArray.put(
            JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
        )

        val knownModel = GroqModels.findById(GroqModels.sanitizeModelId(modelId))
        val contextLimit = knownModel?.contextWindowTokens ?: 8192
        val maxHistoryTokenBudget = (contextLimit - estimateTokens(systemPrompt) - estimateTokens(safePrompt) - 1024)
            .coerceAtLeast(256)

        val trimmedReversed = mutableListOf<MessageEntity>()
        var accumulatedHistoryTokens = 0
        for (msg in history
            .filter { !it.isError && (it.content.isNotBlank() || !it.imageDataUri.isNullOrBlank()) }
            .takeLast(16)
            .asReversed()) {
            val msgTokens = estimateTokens(msg.content) + 12
            if (trimmedReversed.isNotEmpty() && accumulatedHistoryTokens + msgTokens > maxHistoryTokenBudget) {
                break
            }
            if (trimmedReversed.isEmpty() && msgTokens > maxHistoryTokenBudget) {
                break
            }
            accumulatedHistoryTokens += msgTokens
            trimmedReversed.add(msg)
        }
        val contextSlice = trimmedReversed.asReversed()

        for (msg in contextSlice) {
            val role = if (msg.role == "assistant") "assistant" else "user"
            if (role == "user" && !msg.imageDataUri.isNullOrBlank() && visionSupported) {
                val parts = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", msg.content.ifBlank { "Analyze this image." })
                    })
                    put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            put("url", msg.imageDataUri)
                        })
                    })
                }
                messagesArray.put(JSONObject().apply {
                    put("role", "user")
                    put("content", parts)
                })
            } else {
                val text = if (!msg.imageDataUri.isNullOrBlank()) {
                    "[Image was attached earlier] ${msg.content}".trim()
                } else {
                    msg.content.trim()
                }
                if (text.isNotEmpty()) {
                    messagesArray.put(JSONObject().apply {
                        put("role", role)
                        put("content", text)
                    })
                }
            }
        }

        if (!currentImageDataUri.isNullOrBlank() && visionSupported) {
            val parts = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", safePrompt)
                })
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply {
                        put("url", currentImageDataUri)
                    })
                })
            }
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", parts)
            })
        } else {
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", safePrompt)
            })
        }

        val totalEstimatedInputTokens = estimateTokens(systemPrompt) + accumulatedHistoryTokens + estimateTokens(safePrompt) + 64
        val safeMaxTokens = GroqModels.computeSafeMaxTokens(modelId, totalEstimatedInputTokens)

        return JSONObject().apply {
            put("model", modelId)
            put("messages", messagesArray)
            put("temperature", 0.7)
            put("max_tokens", safeMaxTokens)
        }
    }

    private fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        return (text.length / 3) + 4
    }

    private fun buildSystemPrompt(
        language: AssistantLanguage,
        currentUserPrompt: String,
        memoryContextPrompt: String? = null
    ): String {
        val detectedDirective = when (detectPromptLanguageHint(currentUserPrompt)) {
            PromptLanguageHint.URDU_SCRIPT ->
                "CRITICAL LANGUAGE RULE: The user wrote in Urdu script (اردو). You MUST respond in clear, polite, fluent Urdu script (اردو), unless they explicitly ask you to translate or answer in another language."
            PromptLanguageHint.ROMAN_URDU ->
                "CRITICAL LANGUAGE RULE: The user wrote in Roman Urdu (Urdu written in the Latin/English alphabet). You MUST respond naturally in polite, easy-to-read Roman Urdu, keeping technical terms clear where helpful, unless they explicitly ask you to reply in Urdu script or English."
            PromptLanguageHint.AUTO -> {
                val fallbackHint = when (language) {
                    AssistantLanguage.URDU -> "Urdu script (اردو)"
                    AssistantLanguage.ROMAN_URDU -> "Roman Urdu"
                    AssistantLanguage.ENGLISH -> "English"
                }
                "CRITICAL LANGUAGE RULE: Automatically detect the exact language and script of the user's latest message (English, Urdu script اردو, Roman Urdu, or any other language) and reply in that EXACT same language and script. Only if the input has no clear language (such as code or an image alone), respond in $fallbackHint."
            }
        }

        val basePrompt = """
            You are ZS NEXUS AI — "A Smart Mind by ZS Empire", an intelligent, accurate, and helpful multilingual AI assistant crafted by ZS Empire.
            Provide accurate, structured, and helpful answers using clean Markdown formatting (headings, bullet lists, and fenced code blocks with language tags when sharing code).
            $detectedDirective
        """.trimIndent()

        return if (memoryContextPrompt.isNullOrBlank()) {
            basePrompt
        } else {
            "$basePrompt\n\n$memoryContextPrompt"
        }
    }

    internal enum class PromptLanguageHint {
        URDU_SCRIPT,
        ROMAN_URDU,
        AUTO
    }

    private fun extractApiError(rawBody: String, statusCode: Int): String {
        val extracted = try {
            val json = JSONObject(rawBody)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        return extracted?.trim() ?: rawBody.trim().ifEmpty { "HTTP $statusCode" }
    }

    private fun parseErrorMessage(
        statusCode: Int,
        rawBody: String,
        modelId: String,
        hasImage: Boolean
    ): String {
        val detailed = extractApiError(rawBody, statusCode)
        return when (statusCode) {
            400 -> if (hasImage) "Bad Request (400) for '$modelId': $detailed" else "Bad Request (400): $detailed"
            401, 403 -> "Unauthorized ($statusCode): Your Groq API key is invalid or expired. ($detailed)"
            404 -> "Model Not Found (404): Model '$modelId' was not found or is unavailable on Groq. ($detailed)"
            429 -> "Rate Limit (429): Too many requests or quota exceeded. ($detailed)"
            in 500..599 -> "Server Error ($statusCode): Groq API is temporarily unavailable. ($detailed)"
            else -> "API Error ($statusCode): $detailed"
        }
    }

    private class ApiHttpException(val statusCode: Int, message: String) : IOException(message)

    companion object {
        const val GROQ_BASE_URL = "https://api.groq.com/openai/v1"
        const val GROQ_CHAT_COMPLETIONS_URL = "$GROQ_BASE_URL/chat/completions"
        const val GROQ_MODELS_URL = "$GROQ_BASE_URL/models"

        fun validateApiKeyFormat(rawKey: String): String? {
            val trimmed = rawKey.trim()
            if (trimmed.isEmpty()) {
                return "Please enter your Groq API key (starting with gsk_)."
            }
            if (trimmed.any { it.isWhitespace() }) {
                return "API key must not contain spaces or line breaks."
            }
            if (trimmed.equals("YOUR_GROQ_API_KEY", ignoreCase = true) ||
                trimmed.equals("gsk_...", ignoreCase = true) ||
                trimmed.length < 16
            ) {
                return "This does not look like a valid Groq API key. Paste your complete key from console.groq.com."
            }
            if (!trimmed.startsWith("gsk_")) {
                return "Groq API keys normally start with 'gsk_'. Please double-check your key."
            }
            return null
        }

        private val romanUrduKeywordRegex = Regex(
            pattern = "\\b(kya|kaise|kaisa|kaisi|hain|hoon|mujhe|mera|meri|mere|aap|tum|karo|karein|karna|karne|batao|batayein|samjhao|sikhao|seekhna|likho|kyun|kyunki|kyu|kahan|kab|kaun|nahi|nhi|haan|shukriya|meherbani|zaroor|bilkul|bohat|bahut|thoda|theek|thik|accha|acha|yaar|bhai|chahiye|chahie|madad|maloom|sakta|sakti|sakte|raha|rahi|rahe|wala|wali|wale|lekin|magar|agar|abhi|aaj|kal|sab|kuch|koi|yeh|woh|sirf|jaldi|dena|lena|gaya|gayi|gaye|chuka|chuki|tarah|liye|saath|baad|pehle|upar|neeche|andar|bahar|kisi|apna|apni|apne|tumhara|hamara|humara|kitna|kitni|kitne|jab|tab|phir|bhi|mein)\\b",
            option = RegexOption.IGNORE_CASE
        )

        internal fun detectPromptLanguageHint(prompt: String): PromptLanguageHint {
            if (prompt.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }) {
                return PromptLanguageHint.URDU_SCRIPT
            }
            if (romanUrduKeywordRegex.containsMatchIn(prompt)) {
                return PromptLanguageHint.ROMAN_URDU
            }
            return PromptLanguageHint.AUTO
        }
    }
}

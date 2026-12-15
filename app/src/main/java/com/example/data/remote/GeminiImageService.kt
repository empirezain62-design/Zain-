package com.example.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.local.SecretRedactor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed interface GeminiImageResult {
    data class Success(
        val imageDataUri: String,
        val caption: String,
        val modelUsed: String
    ) : GeminiImageResult

    data class Error(
        val message: String,
        val isAuthError: Boolean = false,
        val isQuotaExhausted: Boolean = false
    ) : GeminiImageResult
}

/**
 * Generates and edits images via the Gemini API using an end-user provided Gemini API key.
 * Keys are sent only in the `x-goog-api-key` HTTP header (never in URLs) and all diagnostics
 * are redacted via [SecretRedactor].
 */
class GeminiImageService(
    private val baseUrl: String = GEMINI_BASE_URL,
    private val primaryModel: String = PRIMARY_IMAGE_MODEL,
    private val fallbackModel: String? = FALLBACK_IMAGE_MODEL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateImage(
        apiKey: String,
        prompt: String,
        referenceImageDataUri: String? = null
    ): GeminiImageResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext GeminiImageResult.Error(
                message = "Please enter your Gemini API key in Settings to generate images.",
                isAuthError = true
            )
        }

        val cleanPrompt = prompt.trim().ifBlank {
            if (!referenceImageDataUri.isNullOrBlank()) "Enhance and reimagine this image." else ""
        }
        if (cleanPrompt.isEmpty()) {
            return@withContext GeminiImageResult.Error("Please describe the image you want Gemini to create.")
        }

        val modelsToTry = buildList {
            add(primaryModel)
            if (!fallbackModel.isNullOrBlank() && !fallbackModel.equals(primaryModel, ignoreCase = true)) {
                add(fallbackModel)
            }
        }

        var lastError: GeminiImageResult.Error? = null
        for ((index, modelId) in modelsToTry.withIndex()) {
            val attemptResult = executeGenerateRequest(
                apiKey = cleanKey,
                modelId = modelId,
                prompt = cleanPrompt,
                referenceImageDataUri = referenceImageDataUri
            )
            when (attemptResult) {
                is AttemptOutcome.Succeeded -> return@withContext attemptResult.result
                is AttemptOutcome.NotFoundForFallback -> {
                    lastError = attemptResult.error
                    if (index == modelsToTry.lastIndex) {
                        return@withContext attemptResult.error
                    }
                }
                is AttemptOutcome.Failed -> return@withContext attemptResult.error
            }
        }

        lastError ?: GeminiImageResult.Error("Unable to generate image with Gemini.")
    }

    private sealed interface AttemptOutcome {
        data class Succeeded(val result: GeminiImageResult.Success) : AttemptOutcome
        data class NotFoundForFallback(val error: GeminiImageResult.Error) : AttemptOutcome
        data class Failed(val error: GeminiImageResult.Error) : AttemptOutcome
    }

    private fun executeGenerateRequest(
        apiKey: String,
        modelId: String,
        prompt: String,
        referenceImageDataUri: String?
    ): AttemptOutcome {
        return try {
            val partsArray = JSONArray()
            extractBase64InlineData(referenceImageDataUri)?.let { (mime, base64Data) ->
                partsArray.put(
                    JSONObject().apply {
                        put(
                            "inlineData",
                            JSONObject().apply {
                                put("mimeType", mime)
                                put("data", base64Data)
                            }
                        )
                    }
                )
            }
            partsArray.put(JSONObject().apply { put("text", prompt) })

            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().apply {
                        put(
                            JSONObject().apply {
                                put("role", "user")
                                put("parts", partsArray)
                            }
                        )
                    }
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("responseModalities", JSONArray().apply {
                            put("TEXT")
                            put("IMAGE")
                        })
                    }
                )
            }

            val endpoint = "${baseUrl.trimEnd('/')}/models/$modelId:generateContent"
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("x-goog-api-key", apiKey)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detailed = extractApiError(rawBody, response.code)
                    val safeDetail = SecretRedactor.redact(detailed)
                    return when (response.code) {
                        400 -> AttemptOutcome.Failed(
                            GeminiImageResult.Error("Gemini rejected the image prompt (400): $safeDetail")
                        )
                        401, 403 -> AttemptOutcome.Failed(
                            GeminiImageResult.Error(
                                "Unauthorized (${response.code}): Your Gemini API key is invalid or lacks permission. ($safeDetail)",
                                isAuthError = true
                            )
                        )
                        404 -> AttemptOutcome.NotFoundForFallback(
                            GeminiImageResult.Error("Gemini image model '$modelId' unavailable (404): $safeDetail")
                        )
                        429 -> AttemptOutcome.Failed(
                            GeminiImageResult.Error(
                                "Gemini quota or rate limit reached (429): $safeDetail",
                                isQuotaExhausted = true
                            )
                        )
                        in 500..599 -> AttemptOutcome.Failed(
                            GeminiImageResult.Error("Gemini service temporarily unavailable (${response.code}): $safeDetail")
                        )
                        else -> AttemptOutcome.Failed(
                            GeminiImageResult.Error("Gemini error (${response.code}): $safeDetail")
                        )
                    }
                }

                parseSuccessResponse(rawBody, modelId)
            }
        } catch (_: SocketTimeoutException) {
            AttemptOutcome.Failed(
                GeminiImageResult.Error("Network timeout while generating image with Gemini. Please try again.")
            )
        } catch (_: UnknownHostException) {
            AttemptOutcome.Failed(
                GeminiImageResult.Error("Unable to reach generativelanguage.googleapis.com. Check your internet connection.")
            )
        } catch (_: JSONException) {
            AttemptOutcome.Failed(
                GeminiImageResult.Error("Invalid response received from Gemini API.")
            )
        } catch (e: IOException) {
            AttemptOutcome.Failed(
                GeminiImageResult.Error(
                    "Network error: ${SecretRedactor.redact(e.localizedMessage ?: "Unable to connect to Gemini API.")}"
                )
            )
        } catch (e: Exception) {
            AttemptOutcome.Failed(
                GeminiImageResult.Error(
                    "Image generation failed: ${SecretRedactor.redact(e.localizedMessage ?: "Unexpected error.")}"
                )
            )
        }
    }

    private fun parseSuccessResponse(rawBody: String, modelId: String): AttemptOutcome {
        val json = try {
            JSONObject(rawBody)
        } catch (_: JSONException) {
            return AttemptOutcome.Failed(GeminiImageResult.Error("Invalid JSON response from Gemini."))
        }

        val candidates = json.optJSONArray("candidates")
        val firstCandidate = candidates?.optJSONObject(0)
        if (firstCandidate == null) {
            val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            val message = if (blockReason.isNotBlank()) {
                "Gemini did not generate an image (blocked: $blockReason). Please adjust your prompt."
            } else {
                "Gemini returned no candidates for this prompt."
            }
            return AttemptOutcome.Failed(GeminiImageResult.Error(message))
        }

        val content = firstCandidate.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val textSegments = mutableListOf<String>()
        var extractedMime: String? = null
        var extractedBase64: String? = null

        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val text = part.optString("text").takeIf { it.isNotBlank() && it != "null" }
                if (text != null) {
                    textSegments.add(text.trim())
                }
                val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                if (inlineData != null && extractedBase64 == null) {
                    val data = inlineData.optString("data").trim()
                    val mime = inlineData.optString("mimeType")
                        .ifBlank { inlineData.optString("mime_type") }
                        .ifBlank { "image/png" }
                    if (data.isNotEmpty()) {
                        extractedBase64 = data
                        extractedMime = mime
                    }
                }
            }
        }

        if (extractedBase64 == null) {
            val finishReason = firstCandidate.optString("finishReason").orEmpty()
            val captionNote = textSegments.joinToString("\n").takeIf { it.isNotBlank() }
            val detail = when {
                captionNote != null -> captionNote
                finishReason.isNotBlank() -> "Gemini returned no image (finishReason: $finishReason)."
                else -> "Gemini did not return an image in its response. Try a clearer visual prompt."
            }
            return AttemptOutcome.Failed(GeminiImageResult.Error(SecretRedactor.redact(detail)))
        }

        val safeDataUri = normalizeImageDataUriForStorage(
            mimeType = extractedMime ?: "image/png",
            rawBase64 = extractedBase64
        )
        val caption = textSegments.joinToString("\n\n").ifBlank {
            "Generated with Gemini ($modelId)"
        }
        return AttemptOutcome.Succeeded(
            GeminiImageResult.Success(
                imageDataUri = safeDataUri,
                caption = caption,
                modelUsed = modelId
            )
        )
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

    private fun extractBase64InlineData(dataUri: String?): Pair<String, String>? {
        if (dataUri.isNullOrBlank()) return null
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex <= 0) return null
        val header = dataUri.substring(0, commaIndex)
        val payload = dataUri.substring(commaIndex + 1).trim()
        if (payload.isEmpty()) return null
        val mime = header.removePrefix("data:").substringBefore(';').ifBlank { "image/jpeg" }
        return mime to payload
    }

    /**
     * Ensures generated base64 images fit safely inside SQLite CursorWindow limits on Android
     * by downscaling and JPEG-compressing unusually large payloads (> 900 KB base64).
     */
    private fun normalizeImageDataUriForStorage(mimeType: String, rawBase64: String): String {
        val cleanBase64 = rawBase64.replace("\\s+".toRegex(), "")
        if (cleanBase64.length <= MAX_STORED_BASE64_CHARS) {
            return "data:$mimeType;base64,$cleanBase64"
        }
        return try {
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return "data:$mimeType;base64,$cleanBase64"

            val maxDim = maxOf(original.width, original.height)
            val scaled = if (maxDim > MAX_STORED_EDGE_PX) {
                val scale = MAX_STORED_EDGE_PX.toFloat() / maxDim.toFloat()
                val targetW = (original.width * scale).toInt().coerceAtLeast(1)
                val targetH = (original.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                    if (it !== original) original.recycle()
                }
            } else {
                original
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            scaled.recycle()
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Exception) {
            "data:$mimeType;base64,$cleanBase64"
        }
    }

    companion object {
        const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val PRIMARY_IMAGE_MODEL = "gemini-2.5-flash-image"
        const val FALLBACK_IMAGE_MODEL = "gemini-2.0-flash-preview-image-generation"
        private const val MAX_STORED_BASE64_CHARS = 900_000
        private const val MAX_STORED_EDGE_PX = 1280

        fun validateApiKeyFormat(rawKey: String): String? {
            val trimmed = rawKey.trim()
            if (trimmed.isEmpty()) {
                return "Please enter your Gemini API key (starting with AIza)."
            }
            if (trimmed.any { it.isWhitespace() }) {
                return "API key must not contain spaces or line breaks."
            }
            if (trimmed.equals("YOUR_GEMINI_API_KEY", ignoreCase = true) ||
                trimmed.equals("AIza...", ignoreCase = true) ||
                trimmed.length < 20
            ) {
                return "This does not look like a valid Gemini API key. Paste your complete key from aistudio.google.com."
            }
            if (!trimmed.startsWith("AIza")) {
                return "Gemini API keys normally start with 'AIza'. Please double-check your key."
            }
            return null
        }

        private val englishImageGenRegex = Regex(
            pattern = "\\b(generate|create|make|draw|paint|sketch|render|design|illustrate|produce)\\s+(?:me\\s+)?(?:an?\\s+|the\\s+|some\\s+)?(?:[a-z]+\\s+){0,3}(image|picture|photo|artwork|art|illustration|wallpaper|logo|portrait|avatar|poster|icon)\\b",
            option = RegexOption.IGNORE_CASE
        )
        private val romanUrduImageGenRegex = Regex(
            pattern = "\\b(tasveer|tasvir|photo|pic|image|picture|wallpaper|logo)\\s+(banao|bana|banado|bana\\s+do|banayein|create\\s+karo|generate\\s+karo)\\b|\\b(banao|banado|bana\\s+do)\\s+(?:ek\\s+)?(?:[a-z]+\\s+){0,3}(tasveer|tasvir|photo|image|picture)\\b",
            option = RegexOption.IGNORE_CASE
        )
        private val urduImageGenRegex = Regex(
            pattern = "(تصویر|فوٹو|امیج|پکچر|وال پیپر|لوگو)\\s*(بناؤ|بنائیں|بنا\\s*دو|تخلیق|جنریٹ)"
        )

        fun detectImageGenIntent(prompt: String): Boolean {
            val trimmed = prompt.trim()
            if (trimmed.isEmpty()) return false
            return englishImageGenRegex.containsMatchIn(trimmed) ||
                romanUrduImageGenRegex.containsMatchIn(trimmed) ||
                urduImageGenRegex.containsMatchIn(trimmed)
        }
    }
}

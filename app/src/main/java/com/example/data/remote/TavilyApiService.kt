package com.example.data.remote

import com.example.data.local.SecretRedactor
import kotlinx.coroutines.CompletableDeferred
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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SearchSource(
    val title: String,
    val url: String,
    val content: String
)

data class TavilySearchResponse(
    val query: String,
    val results: List<SearchSource>
)

sealed interface TavilyResult {
    data class Success(val data: TavilySearchResponse) : TavilyResult
    data class Error(val message: String, val isAuthError: Boolean = false, val isQuotaExhausted: Boolean = false) : TavilyResult
}

private data class CachedTavilyEntry(
    val response: TavilySearchResponse,
    val cachedAtMs: Long
)

class TavilyApiService(
    private val baseUrl: String = TAVILY_SEARCH_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val responseCache = ConcurrentHashMap<String, CachedTavilyEntry>()
    private val inFlightRequests = ConcurrentHashMap<String, CompletableDeferred<TavilyResult>>()
    private val quotaExhaustedKeyHashes = ConcurrentHashMap.newKeySet<Int>()

    fun clearQuotaAndCacheForKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isNotEmpty()) {
            quotaExhaustedKeyHashes.remove(trimmed.hashCode())
        } else {
            quotaExhaustedKeyHashes.clear()
        }
        responseCache.clear()
    }

    suspend fun search(
        apiKey: String,
        query: String,
        searchDepth: String = "basic",
        maxResults: Int = 5
    ): TavilyResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext TavilyResult.Error(
                "Tavily API key is not configured. Please add your Tavily API key in Settings to use web search.",
                isAuthError = true
            )
        }

        val safeQuery = query.trim()
        if (safeQuery.isEmpty()) {
            return@withContext TavilyResult.Error("Search query cannot be empty.")
        }

        val keyHash = trimmedKey.hashCode()
        if (quotaExhaustedKeyHashes.contains(keyHash)) {
            return@withContext TavilyResult.Error(
                "Tavily monthly search credit limit has been reached. Normal AI chat continues without web search.",
                isQuotaExhausted = true
            )
        }

        val normalizedQuery = safeQuery.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        val cacheKey = "$keyHash|$searchDepth|$maxResults|$normalizedQuery"
        val now = clockMs()
        responseCache[cacheKey]?.let { cached ->
            if (now - cached.cachedAtMs <= CACHE_TTL_MS) {
                return@withContext TavilyResult.Success(cached.response)
            } else {
                responseCache.remove(cacheKey)
            }
        }

        val newDeferred = CompletableDeferred<TavilyResult>()
        val existingDeferred = inFlightRequests.putIfAbsent(cacheKey, newDeferred)
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        val result = try {
            val payload = JSONObject().apply {
                put("api_key", trimmedKey)
                put("query", safeQuery)
                put("search_depth", searchDepth)
                put("max_results", maxResults)
                put("include_answer", true)
            }

            val request = Request.Builder()
                .url(baseUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer $trimmedKey")
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val code = response.code
                    val errorDetail = parseTavilyError(rawBody, code)
                    return@use when (code) {
                        401, 403 -> TavilyResult.Error(
                            "Unauthorized ($code): Invalid Tavily API key. $errorDetail",
                            isAuthError = true
                        )
                        429, 432, 433 -> {
                            quotaExhaustedKeyHashes.add(keyHash)
                            TavilyResult.Error(
                                "Tavily Rate Limit / Quota Exhausted ($code): You have reached your monthly credit limit. $errorDetail",
                                isQuotaExhausted = true
                            )
                        }
                        else -> TavilyResult.Error("Tavily Web Search Error ($code): $errorDetail")
                    }
                }

                val json = JSONObject(rawBody)
                val queryStr = json.optString("query", safeQuery)
                val resultsArray = json.optJSONArray("results") ?: JSONArray()
                val sources = mutableListOf<SearchSource>()

                for (i in 0 until resultsArray.length()) {
                    val item = resultsArray.optJSONObject(i) ?: continue
                    val title = item.optString("title", "Untitled Source").trim()
                    val url = item.optString("url", "").trim()
                    val content = item.optString("content", "").trim()
                    if (url.isNotEmpty() && (url.startsWith("https://") || url.startsWith("http://"))) {
                        sources.add(SearchSource(title = title.ifBlank { url }, url = url, content = content))
                    }
                }

                if (sources.isEmpty()) {
                    val answer = json.optString("answer", "").trim()
                    if (answer.isNotEmpty()) {
                        sources.add(
                            SearchSource(
                                title = "Tavily Summary",
                                url = "https://tavily.com",
                                content = answer
                            )
                        )
                    }
                }

                val searchResponse = TavilySearchResponse(query = queryStr, results = sources)
                if (responseCache.size >= MAX_CACHE_ENTRIES) {
                    responseCache.clear()
                }
                responseCache[cacheKey] = CachedTavilyEntry(searchResponse, clockMs())
                TavilyResult.Success(searchResponse)
            }
        } catch (e: SocketTimeoutException) {
            TavilyResult.Error("Tavily search timeout: The request took too long. Please try again.")
        } catch (e: UnknownHostException) {
            TavilyResult.Error("Network error: Unable to reach api.tavily.com. Check your internet connection.")
        } catch (e: JSONException) {
            TavilyResult.Error("Invalid response format received from Tavily API.")
        } catch (e: IOException) {
            TavilyResult.Error("Network error: ${SecretRedactor.redact(e.localizedMessage ?: "Unable to reach Tavily API.")}")
        } catch (e: Exception) {
            TavilyResult.Error("Unexpected search error: ${SecretRedactor.redact(e.localizedMessage ?: "Failed to perform web search.")}")
        } finally {
            inFlightRequests.remove(cacheKey, newDeferred)
        }

        newDeferred.complete(result)
        result
    }

    private fun parseTavilyError(rawBody: String, statusCode: Int): String {
        val message = try {
            val json = JSONObject(rawBody)
            json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
                ?: json.optJSONObject("detail")?.optString("error")?.takeIf { it.isNotBlank() }
                ?: json.optString("detail").takeIf { it.isNotBlank() }
                ?: rawBody.trim().ifEmpty { "HTTP $statusCode" }
        } catch (_: Exception) {
            rawBody.trim().ifEmpty { "HTTP $statusCode" }
        }
        return SecretRedactor.redact(message)
    }

    companion object {
        const val TAVILY_SEARCH_URL = "https://api.tavily.com/search"
        private const val CACHE_TTL_MS = 10 * 60 * 1000L
        private const val MAX_CACHE_ENTRIES = 24

        private val liveSearchRegex = Regex(
            pattern = "\\b(latest|breaking|news|today|current|weather|price|stock|score|match|update|schedule|recent|election|live|now|2026|who won|what happened|aj|taaza|khabar|aaj|hal hi mein|aajkal|search the web|search internet|browse)\\b",
            option = RegexOption.IGNORE_CASE
        )

        fun requiresLiveSearch(prompt: String): Boolean {
            return liveSearchRegex.containsMatchIn(prompt)
        }

        fun validateApiKeyFormat(rawKey: String): String? {
            val trimmed = rawKey.trim()
            if (trimmed.isEmpty()) {
                return "Please enter your Tavily API key (starting with tvly-)."
            }
            if (trimmed.any { it.isWhitespace() }) {
                return "API key must not contain spaces or line breaks."
            }
            if (trimmed.length < 10) {
                return "This does not look like a valid Tavily API key."
            }
            if (!trimmed.startsWith("tvly-")) {
                return "Tavily API keys normally start with 'tvly-'. Please verify your key."
            }
            return null
        }
    }
}

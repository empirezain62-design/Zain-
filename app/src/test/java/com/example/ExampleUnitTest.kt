package com.example

import com.example.data.local.MessageEntity
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import com.example.data.remote.GroqApiService
import com.example.data.remote.GroqResult
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleUnitTest {

    @Test
    fun `model catalog sanitization and vision detection work cleanly`() {
        assertEquals(5, GroqModels.catalog.size)
        assertEquals("llama-3.3-70b-versatile", GroqModels.sanitizeModelId("Llama 3.3 70B Versatile"))
        assertEquals("llama-3.1-8b-instant", GroqModels.sanitizeModelId("Llama 3.1 8B Instant"))
        assertEquals("openai/gpt-oss-120b", GroqModels.sanitizeModelId("openai/gpt-oss-120b"))
        assertEquals("openai/gpt-oss-20b", GroqModels.sanitizeModelId("openai/gpt-oss-20b"))
        assertEquals("qwen/qwen3.8-27b", GroqModels.sanitizeModelId("qwen/qwen3.8-27b"))

        assertFalse(GroqModels.supportsVision("llama-3.3-70b-versatile"))
        assertFalse(GroqModels.supportsVision("llama-3.1-8b-instant"))
        assertTrue(GroqModels.supportsVision("qwen/qwen3.8-27b"))
        assertTrue(GroqModels.supportsVision("custom-vision-model"))
    }

    @Test
    fun `test llama 3_3 70b versatile english urdu context and coding`() = runTest {
        verifyModelFullSuite(
            modelId = "llama-3.3-70b-versatile",
            expectedReplacementIfRetired = "openai/gpt-oss-120b"
        )
    }

    @Test
    fun `test llama 3_1 8b instant english urdu context and coding`() = runTest {
        verifyModelFullSuite(
            modelId = "llama-3.1-8b-instant",
            expectedReplacementIfRetired = "openai/gpt-oss-20b"
        )
    }

    @Test
    fun `test groq error handling for 400 401 404 429 500 and timeout`() = runTest {
        val statusCodeRef = AtomicReference(400)
        val bodyRef = AtomicReference("""{"error":{"message":"Invalid temperature parameter"}}""")
        val delayMsRef = AtomicReference(0L)

        val server = HttpServer.create(InetSocketAddress(0), 0)
        server.createContext("/openai/v1/models") { ex ->
            respondJson(
                ex,
                200,
                """{"data":[{"id":"openai/gpt-oss-120b"},{"id":"llama-3.3-70b-versatile"},{"id":"llama-3.1-8b-instant"}]}"""
            )
        }
        server.createContext("/openai/v1/chat/completions") { ex ->
            val delay = delayMsRef.get()
            if (delay > 0) Thread.sleep(delay)
            respondJson(ex, statusCodeRef.get(), bodyRef.get())
        }
        server.start()

        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}/openai/v1"
            val shortTimeoutClient = OkHttpClient.Builder()
                .connectTimeout(1, TimeUnit.SECONDS)
                .readTimeout(400, TimeUnit.MILLISECONDS)
                .build()
            val service = GroqApiService(baseUrl = baseUrl, client = shortTimeoutClient)
            val settings = AppSettings(
                groqApiKey = "gsk_test_key",
                selectedModelId = "openai/gpt-oss-120b"
            )

            // 400 Bad Request
            statusCodeRef.set(400)
            bodyRef.set("""{"error":{"message":"Invalid temperature parameter"}}""")
            val res400 = service.sendChatCompletion(settings, emptyList(), "Hi", null) as GroqResult.Error
            assertTrue(res400.message.contains("400"))
            assertTrue(res400.message.contains("Invalid temperature parameter"))

            // 401 Unauthorized
            statusCodeRef.set(401)
            bodyRef.set("""{"error":{"message":"Invalid API Key"}}""")
            val res401 = service.sendChatCompletion(settings, emptyList(), "Hi", null) as GroqResult.Error
            assertTrue(res401.isAuthError)
            assertTrue(res401.message.contains("401"))

            // 404 Model Not Found
            statusCodeRef.set(404)
            bodyRef.set("""{"error":{"message":"The model `llama-3.3-70b-versatile` does not exist"}}""")
            val res404 = service.sendChatCompletion(
                settings.copy(selectedModelId = "llama-3.3-70b-versatile"),
                emptyList(),
                "Hi",
                null
            ) as GroqResult.ModelUnavailable
            assertTrue(res404.message.contains("404"))
            assertEquals("openai/gpt-oss-120b", res404.replacementModelId)

            // 429 Rate Limit
            statusCodeRef.set(429)
            bodyRef.set("""{"error":{"message":"Rate limit exceeded for tokens per minute"}}""")
            val res429 = service.sendChatCompletion(settings, emptyList(), "Hi", null) as GroqResult.Error
            assertTrue(res429.message.contains("429"))

            // 500 Server Error
            statusCodeRef.set(500)
            bodyRef.set("""{"error":{"message":"Internal upstream error"}}""")
            val res500 = service.sendChatCompletion(settings, emptyList(), "Hi", null) as GroqResult.Error
            assertTrue(res500.message.contains("500"))

            // Network Timeout
            delayMsRef.set(1200L)
            val resTimeout = service.sendChatCompletion(settings, emptyList(), "Hi", null) as GroqResult.Error
            assertTrue(resTimeout.message.contains("timeout", ignoreCase = true))
        } finally {
            server.stop(0)
        }
    }

    private suspend fun verifyModelFullSuite(
        modelId: String,
        expectedReplacementIfRetired: String
    ) {
        val capturedPayloads = mutableListOf<JSONObject>()
        val capturedAuth = AtomicReference("")
        val capturedContentType = AtomicReference("")

        val server = HttpServer.create(InetSocketAddress(0), 0)
        server.createContext("/openai/v1/models") { ex ->
            respondJson(
                ex,
                200,
                """{"data":[{"id":"$modelId"},{"id":"openai/gpt-oss-120b"},{"id":"openai/gpt-oss-20b"},{"id":"qwen/qwen3.8-27b"}]}"""
            )
        }
        server.createContext("/openai/v1/chat/completions") { ex ->
            capturedAuth.set(ex.requestHeaders.getFirst("Authorization").orEmpty())
            capturedContentType.set(ex.requestHeaders.getFirst("Content-Type").orEmpty())
            val reqBody = ex.requestBody.bufferedReader().readText()
            val reqJson = JSONObject(reqBody)
            capturedPayloads.add(reqJson)

            val lastUserText = reqJson.getJSONArray("messages")
                .let { arr -> arr.getJSONObject(arr.length() - 1).getString("content") }
            val reply = when {
                lastUserText.contains("اردو") -> "وعلیکم السلام! میں بالکل ٹھیک ہوں۔"
                lastUserText.contains("Kotlin", ignoreCase = true) -> "```kotlin\nfun greet() = \"Hello\"\n```"
                else -> "Response from $modelId: Context confirmed."
            }
            respondJson(
                ex,
                200,
                """{"id":"chatcmpl-test","model":"$modelId","choices":[{"index":0,"message":{"role":"assistant","content":${JSONObject.quote(reply)}},"finish_reason":"stop"}]}"""
            )
        }
        server.start()

        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}/openai/v1"
            val service = GroqApiService(baseUrl = baseUrl)
            val settings = AppSettings(
                groqApiKey = "gsk_unit_test_secret",
                selectedModelId = modelId,
                language = AssistantLanguage.ENGLISH
            )

            // 1. Simple English question
            val englishRes = service.sendChatCompletion(settings, emptyList(), "What is 2 + 2?", null)
            assertTrue(englishRes is GroqResult.Success)
            assertEquals("Bearer gsk_unit_test_secret", capturedAuth.get())
            assertTrue(capturedContentType.get().startsWith("application/json"))
            assertEquals(modelId, capturedPayloads.last().getString("model"))
            assertTrue(capturedPayloads.last().has("temperature"))
            assertTrue(capturedPayloads.last().has("max_tokens"))

            // 2. Urdu question
            val urduRes = service.sendChatCompletion(
                settings.copy(language = AssistantLanguage.URDU),
                emptyList(),
                "آپ کا حال کیسا ہے؟ اردو میں بتائیں",
                null
            ) as GroqResult.Success
            assertTrue(urduRes.reply.contains("وعلیکم السلام"))

            // 3. Multi-turn conversation context
            val history = listOf(
                MessageEntity(id = 1, conversationId = 1, role = "user", content = "My name is Zain."),
                MessageEntity(id = 2, conversationId = 1, role = "assistant", content = "Nice to meet you, Zain!")
            )
            val contextRes = service.sendChatCompletion(settings, history, "What is my name?", null)
            assertTrue(contextRes is GroqResult.Success)
            val sentMessages = capturedPayloads.last().getJSONArray("messages")
            // system + 2 history turns + current user turn = 4
            assertEquals(4, sentMessages.length())
            assertEquals("system", sentMessages.getJSONObject(0).getString("role"))
            assertEquals("My name is Zain.", sentMessages.getJSONObject(1).getString("content"))
            assertEquals("Nice to meet you, Zain!", sentMessages.getJSONObject(2).getString("content"))
            assertEquals("What is my name?", sentMessages.getJSONObject(3).getString("content"))

            // 4. Coding response
            val codingRes = service.sendChatCompletion(
                settings,
                emptyList(),
                "Write a simple Kotlin function",
                null
            ) as GroqResult.Success
            assertTrue(codingRes.reply.contains("fun greet()"))
        } finally {
            server.stop(0)
        }

        // 5. Verify graceful deprecation / unavailable detection when absent from GET /models
        val retiredServer = HttpServer.create(InetSocketAddress(0), 0)
        retiredServer.createContext("/openai/v1/models") { ex ->
            respondJson(
                ex,
                200,
                """{"data":[{"id":"openai/gpt-oss-120b"},{"id":"openai/gpt-oss-20b"},{"id":"qwen/qwen3.8-27b"}]}"""
            )
        }
        retiredServer.start()
        try {
            val service = GroqApiService(baseUrl = "http://127.0.0.1:${retiredServer.address.port}/openai/v1")
            val settings = AppSettings(groqApiKey = "gsk_unit_test_secret", selectedModelId = modelId)
            val retiredRes = service.sendChatCompletion(settings, emptyList(), "Hello", null)
            assertTrue(retiredRes is GroqResult.ModelUnavailable)
            retiredRes as GroqResult.ModelUnavailable
            assertEquals(modelId, retiredRes.requestedModelId)
            assertEquals(expectedReplacementIfRetired, retiredRes.replacementModelId)
        } finally {
            retiredServer.stop(0)
        }
    }

    @Test
    fun `edge cases reject missing api key, blank message, oversized prompt, malformed response, and offline host`() = runTest {
        val service = GroqApiService(baseUrl = "https://invalid.local.nonexistent.example/openai/v1")

        // 1. Missing API key
        val missingKeyRes = service.sendChatCompletion(
            settings = AppSettings(groqApiKey = "", selectedModelId = "openai/gpt-oss-120b"),
            history = emptyList(),
            currentUserPrompt = "Hello",
            currentImageDataUri = null
        ) as GroqResult.Error
        assertTrue(missingKeyRes.isAuthError)

        // 2. Empty / whitespace prompt with no image
        val blankPromptRes = service.sendChatCompletion(
            settings = AppSettings(groqApiKey = "gsk_unit_test_secret", selectedModelId = "openai/gpt-oss-120b"),
            history = emptyList(),
            currentUserPrompt = "   \n  ",
            currentImageDataUri = null
        ) as GroqResult.Error
        assertTrue(blankPromptRes.message.contains("message", ignoreCase = true))

        // 3. Single prompt exceeding 8K context window of llama-3.1-8b-instant
        val hugePrompt = "word ".repeat(8000)
        val overflowRes = service.sendChatCompletion(
            settings = AppSettings(groqApiKey = "gsk_unit_test_secret", selectedModelId = "llama-3.1-8b-instant"),
            history = emptyList(),
            currentUserPrompt = hugePrompt,
            currentImageDataUri = null
        ) as GroqResult.Error
        assertTrue(overflowRes.message.contains("too long", ignoreCase = true))

        // 4. Malformed HTTP 200 HTML response handled cleanly without crash
        val brokenServer = HttpServer.create(InetSocketAddress(0), 0)
        brokenServer.createContext("/openai/v1/models") { ex ->
            respondJson(ex, 200, """{"data":[{"id":"openai/gpt-oss-120b"}]}""")
        }
        brokenServer.createContext("/openai/v1/chat/completions") { ex ->
            val html = "<html><body>Bad Gateway HTML</body></html>".toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(200, html.size.toLong())
            ex.responseBody.use { it.write(html) }
        }
        brokenServer.start()
        try {
            val localService = GroqApiService(baseUrl = "http://127.0.0.1:${brokenServer.address.port}/openai/v1")
            val malformedRes = localService.sendChatCompletion(
                settings = AppSettings(groqApiKey = "gsk_unit_test_secret", selectedModelId = "openai/gpt-oss-120b"),
                history = emptyList(),
                currentUserPrompt = "Hello",
                currentImageDataUri = null
            ) as GroqResult.Error
            assertTrue(malformedRes.message.contains("Invalid response format", ignoreCase = true))
        } finally {
            brokenServer.stop(0)
        }

        // 5. Offline / DNS failure
        val offlineRes = service.sendChatCompletion(
            settings = AppSettings(groqApiKey = "gsk_unit_test_secret", selectedModelId = "openai/gpt-oss-120b"),
            history = emptyList(),
            currentUserPrompt = "Hello",
            currentImageDataUri = null
        ) as GroqResult.Error
        assertFalse(offlineRes.message.contains("gsk_unit_test_secret"))
        assertTrue(offlineRes.message.contains("Network error", ignoreCase = true))
    }

    private fun respondJson(exchange: HttpExchange, statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}

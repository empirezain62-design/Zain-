package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.healing.MemoryContextBuilder
import com.example.data.healing.MemoryExtractor
import com.example.data.healing.SelfDiagnosisEngine
import com.example.data.local.AppDatabase
import com.example.data.local.ApprovalStatus
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ProblemSolutionEntity
import com.example.data.local.SecretRedactor
import com.example.data.local.SettingsDataStore
import com.example.data.local.ValidationStatus
import com.example.data.model.AppSettings
import com.example.data.remote.GroqApiService
import com.example.data.remote.GroqResult
import com.example.data.repository.MemoryHealingRepository
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SelfHealingMemoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settingsDataStore: SettingsDataStore

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsDataStore = SettingsDataStore(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `secret redactor strips api keys and bearer tokens`() {
        val raw = "Failed using Authorization: Bearer gsk_superSecretKey1234567890 on https://api.groq.com"
        val redacted = SecretRedactor.redact(raw)
        assertFalse(redacted.contains("gsk_superSecretKey1234567890"))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun `intelligent memory extractor filters trivial chat and captures high value facts`() {
        assertTrue(MemoryExtractor.extractFromTurn("hello", "Hi! How can I help?", "openai/gpt-oss-120b").isEmpty())
        assertTrue(MemoryExtractor.extractFromTurn("شکریہ", "خوش آمدید!", "llama-3.3-70b-versatile").isEmpty())

        val pref = MemoryExtractor.extractFromTurn(
            userPrompt = "Remember that I prefer concise Kotlin answers and Urdu explanations.",
            assistantReply = "Noted, I will keep responses concise in Kotlin with Urdu notes.",
            modelId = "llama-3.3-70b-versatile"
        )
        assertEquals(1, pref.size)
        assertEquals(MemoryCategory.USER_PREFERENCE, pref.first().category)

        val project = MemoryExtractor.extractFromTurn(
            userPrompt = "My app ZS NEXUS AI uses Android Kotlin Jetpack Compose with Room database and MVVM.",
            assistantReply = "Great architecture setup.",
            modelId = "openai/gpt-oss-120b"
        )
        assertEquals(1, project.size)
        assertEquals(MemoryCategory.PROJECT_DETAIL, project.first().category)
    }

    @Test
    fun `persistent memory context works independently across all groq models`() = runTest {
        val memories = listOf(
            MemoryEntryEntity(
                id = 1L,
                category = MemoryCategory.USER_PREFERENCE,
                title = "Always include Kotlin unit tests",
                content = "User prefers Kotlin code with Robolectric unit tests.",
                tags = "kotlin,robolectric,tests",
                sourceModelId = "openai/gpt-oss-120b",
                isPinned = true
            )
        )
        val verifiedFix = ProblemSolutionEntity(
            id = 1L,
            problemSignature = "groq_http_404_model_unavailable",
            problemDescription = "404 model not found for llama-3.3-70b-versatile",
            rootCause = "Retired model ID on developer tier",
            proposedSolution = "Switch to openai/gpt-oss-120b",
            correctSolution = "Switched to live-verified openai/gpt-oss-120b",
            affectedComponents = "AiModels.kt, GroqApiService.kt",
            testResults = "Verified against /openai/v1/models",
            isVerified = true,
            successCount = 2
        )

        val memoryPrompt = MemoryContextBuilder.buildSystemMemoryContext(
            memories = memories,
            solutions = listOf(verifiedFix),
            currentPrompt = "Fix my 404 model error in Kotlin"
        )
        assertNotNull(memoryPrompt)
        assertTrue(memoryPrompt!!.contains("[Preference]"))
        assertTrue(memoryPrompt.contains("[VERIFIED"))

        // Verify injection works seamlessly on Llama 3.1 8B, GPT-OSS 120B, and Qwen 3.8
        val server = HttpServer.create(InetSocketAddress(0), 0)
        val seenModels = mutableListOf<String>()
        val seenSystemPrompts = mutableListOf<String>()

        server.createContext("/openai/v1/models") { ex ->
            respondJson(
                ex,
                200,
                """{"data":[{"id":"llama-3.1-8b-instant"},{"id":"openai/gpt-oss-120b"},{"id":"qwen/qwen3.8-27b"}]}"""
            )
        }
        server.createContext("/openai/v1/chat/completions") { ex ->
            val reqJson = JSONObject(ex.requestBody.bufferedReader().readText())
            seenModels.add(reqJson.getString("model"))
            seenSystemPrompts.add(reqJson.getJSONArray("messages").getJSONObject(0).getString("content"))
            respondJson(
                ex,
                200,
                """{"id":"c1","model":"${reqJson.getString("model")}","choices":[{"index":0,"message":{"role":"assistant","content":"OK"}}]}"""
            )
        }
        server.start()

        try {
            val api = GroqApiService(baseUrl = "http://127.0.0.1:${server.address.port}/openai/v1")
            val modelsToCheck = listOf("llama-3.1-8b-instant", "openai/gpt-oss-120b", "qwen/qwen3.8-27b")
            for (model in modelsToCheck) {
                val res = api.sendChatCompletion(
                    settings = AppSettings(groqApiKey = "gsk_test_12345678", selectedModelId = model),
                    history = emptyList(),
                    currentUserPrompt = "Help me with Kotlin tests",
                    currentImageDataUri = null,
                    memoryContextPrompt = memoryPrompt
                )
                assertTrue(res is GroqResult.Success)
            }
            assertEquals(modelsToCheck, seenModels)
            assertTrue(seenSystemPrompts.all { it.contains("Always include Kotlin unit tests") })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `full self diagnosis authorized self healing backup rollback and audit flow`() = runTest {
        val server = HttpServer.create(InetSocketAddress(0), 0)
        server.createContext("/openai/v1/models") { ex ->
            respondJson(
                ex,
                200,
                """{"data":[{"id":"openai/gpt-oss-120b"},{"id":"openai/gpt-oss-20b"},{"id":"qwen/qwen3.8-27b"}]}"""
            )
        }
        server.start()

        try {
            val api = GroqApiService(baseUrl = "http://127.0.0.1:${server.address.port}/openai/v1")
            val repo = MemoryHealingRepository(
                context = context,
                memoryDao = db.memoryDao(),
                settingsDataStore = settingsDataStore,
                groqApiService = api,
                networkChecker = { true }
            )

            // Seed user configuration with an unavailable model on the mock Groq account
            settingsDataStore.setSelectedModel("llama-3.3-70b-versatile", useCustom = false)

            val initialSettings = settingsDataStore.settingsFlow.first().copy(
                groqApiKey = "gsk_secret_token_987654321"
            )
            assertEquals("llama-3.3-70b-versatile", initialSettings.selectedModelId)

            // 1. Run Self-Diagnosis
            val report = repo.runDiagnosisAndRegisterProposal(
                reportedIssue = "Llama 3.3 70B returns 404 model not found",
                settings = initialSettings
            )
            assertFalse(report.isHealthy)
            assertNotNull(report.proposalDraft)
            assertEquals("openai/gpt-oss-120b", report.proposalDraft!!.targetValue)

            // Verify configuration was NOT modified blindly prior to authorization
            assertEquals("llama-3.3-70b-versatile", settingsDataStore.settingsFlow.first().selectedModelId)

            val pending = db.memoryDao().observeHealingProposals().first()
            assertEquals(1, pending.size)
            assertEquals(ValidationStatus.VALIDATED_SAFE, pending.first().validationStatus)
            assertEquals(ApprovalStatus.AWAITING_AUTHORIZATION, pending.first().approvalStatus)

            // 2. Authorize & Apply Proposal -> must create backup, apply, verify, and save verified solution
            val exec = repo.approveAndApplyProposal(pending.first().id, verifyLiveEndpoint = false)
            assertTrue(exec.success)
            assertNotNull(exec.snapshotId)
            assertNotNull(exec.verifiedSolutionId)

            val afterFixSettings = settingsDataStore.settingsFlow.first()
            assertEquals("openai/gpt-oss-120b", afterFixSettings.selectedModelId)

            val solutions = db.memoryDao().getProblemSolutionsSnapshot()
            assertEquals(1, solutions.size)
            assertTrue(solutions.first().isVerified)
            assertEquals(1, solutions.first().successCount)

            // 3. Verify same problem occurring again retrieves the verified solution from Problem-Solution Memory
            val repeatDiagnosis = SelfDiagnosisEngine.diagnose(
                reportedIssue = "Llama 3.3 70B model unavailable 404 again",
                settings = initialSettings,
                pendingImageDataUri = null,
                recentLogs = emptyList(),
                knownSolutions = solutions,
                memories = emptyList(),
                liveModelsResult = Result.success(listOf("openai/gpt-oss-120b")),
                networkConnected = true
            )
            assertNotNull(repeatDiagnosis.matchedPriorSolution)
            assertTrue(repeatDiagnosis.matchedPriorSolution!!.isVerified)

            // 4. Test User Control: Edit & Delete Memory
            repo.saveOrUpdateMemory(
                id = null,
                category = MemoryCategory.TECHNICAL_CONFIG,
                title = "Groq Endpoint",
                content = "Use https://api.groq.com/openai/v1 with Bearer gsk_secret_token_987654321",
                tags = "groq,endpoint",
                isPinned = true
            )
            val savedMemories = db.memoryDao().getAllMemoriesSnapshot()
            assertEquals(1, savedMemories.size)
            assertFalse(savedMemories.first().content.contains("gsk_secret_token_987654321"))
            repo.deleteMemory(savedMemories.first().id)
            assertTrue(db.memoryDao().getAllMemoriesSnapshot().isEmpty())

            // 5. Test Rollback restores exact previous working configuration & logs audit trail
            val rollbackRes = repo.rollbackToSnapshot(exec.snapshotId!!)
            assertTrue(rollbackRes.success)
            assertEquals("llama-3.3-70b-versatile", settingsDataStore.settingsFlow.first().selectedModelId)

            val audits = db.memoryDao().getRecentAuditLogs(50)
            assertTrue(audits.any { it.action == "DIAGNOSIS_RUN" })
            assertTrue(audits.any { it.action == "BACKUP_CREATED" })
            assertTrue(audits.any { it.action == "FIX_AUTHORIZED_APPLIED" })
            assertTrue(audits.any { it.action == "ROLLBACK_EXECUTED" })
            assertNull(audits.firstOrNull { it.detail.contains("gsk_secret_token_987654321") })
        } finally {
            server.stop(0)
        }
    }

    private fun respondJson(exchange: HttpExchange, statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}

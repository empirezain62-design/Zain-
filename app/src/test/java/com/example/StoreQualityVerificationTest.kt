package com.example

import android.content.Context
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.SearchSourceCodec
import com.example.data.local.SecretRedactor
import com.example.data.local.SettingsDataStore
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import com.example.data.remote.GeminiImageResult
import com.example.data.remote.GeminiImageService
import com.example.data.remote.GroqApiService
import com.example.data.remote.GroqResult
import com.example.data.remote.SearchSource
import com.example.data.remote.TavilyApiService
import com.example.data.remote.TavilyResult
import com.example.data.repository.ChatRepository
import com.example.ui.ConnectionTestState
import com.example.ui.components.ChatComposer
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.MarkdownRenderer
import com.example.ui.components.OrbState
import com.example.ui.components.WelcomeScreen
import com.example.ui.components.cleanCodeForCopy
import com.example.ui.components.parseCodeLinesForDisplay
import com.example.ui.i18n.AppLocalization
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SidebarDrawerContent
import com.example.ui.theme.ZsNexusTheme
import com.example.voice.VoiceController
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class StoreQualityVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `language switcher supports urdu rtl, roman urdu ltr, and english ltr with persistence`() = runTest {
        assertTrue(AssistantLanguage.URDU.isRtl)
        assertFalse(AssistantLanguage.ROMAN_URDU.isRtl)
        assertFalse(AssistantLanguage.ENGLISH.isRtl)
        assertEquals(
            listOf(AssistantLanguage.URDU, AssistantLanguage.ROMAN_URDU, AssistantLanguage.ENGLISH),
            AssistantLanguage.primaryOptions
        )
        assertEquals(AssistantLanguage.ROMAN_URDU, AssistantLanguage.fromId("roman_ur"))
        assertEquals(AssistantLanguage.ENGLISH, AssistantLanguage.fromId("auto"))
        assertEquals(AssistantLanguage.URDU, AssistantLanguage.fromId("ur"))

        val enStrings = AppLocalization.forLanguage(AssistantLanguage.ENGLISH)
        val urStrings = AppLocalization.forLanguage(AssistantLanguage.URDU)
        val romanStrings = AppLocalization.forLanguage(AssistantLanguage.ROMAN_URDU)

        assertEquals("Voice Input", enStrings.bolKarPoocho)
        assertEquals("آواز سے پیغام", urStrings.bolKarPoocho)
        assertEquals("Voice Input", romanStrings.bolKarPoocho)
        assertTrue(enStrings.attachMediaDescription.contains("video", ignoreCase = true))
        assertTrue(urStrings.attachMediaDescription.contains("ویڈیو"))
        assertEquals("Retry", enStrings.retryLabel)
        assertEquals("دوبارہ کوشش", urStrings.retryLabel)
        assertEquals("Dobara Koshish", romanStrings.retryLabel)
        assertTrue(enStrings.aiDisclaimer.contains("AI can make mistakes"))
        assertTrue(urStrings.aiDisclaimer.contains("AI سے غلطی"))
        assertTrue(romanStrings.aiDisclaimer.contains("ghalti"))

        val store = SettingsDataStore(context)
        store.setLanguage(AssistantLanguage.URDU)
        assertEquals(AssistantLanguage.URDU, SettingsDataStore(context).settingsFlow.first().language)

        store.setLanguage(AssistantLanguage.ROMAN_URDU)
        assertEquals(AssistantLanguage.ROMAN_URDU, SettingsDataStore(context).settingsFlow.first().language)

        store.setLanguage(AssistantLanguage.ENGLISH)
        assertEquals(AssistantLanguage.ENGLISH, SettingsDataStore(context).settingsFlow.first().language)
    }

    @Test
    fun `api key validation rejects bad inputs and redacts groq and tavily keys from errors`() {
        assertNotNull(GroqApiService.validateApiKeyFormat(""))
        assertNotNull(GroqApiService.validateApiKeyFormat("YOUR_GROQ_API_KEY"))
        assertNotNull(GroqApiService.validateApiKeyFormat("gsk_has space_1234567890"))
        assertNotNull(GroqApiService.validateApiKeyFormat("abc1234567890123456"))
        assertNull(GroqApiService.validateApiKeyFormat("gsk_validSampleKeyForTestingOnly123456"))

        val leakedGroq = "Authorization Bearer gsk_secretShouldNeverLeak12345 failed"
        val redactedGroq = SecretRedactor.redact(leakedGroq)
        assertFalse(redactedGroq.contains("gsk_secretShouldNeverLeak12345"))

        val leakedTavily = "Tavily request failed for tvly-secretShouldNeverLeak98765"
        val redactedTavily = SecretRedactor.redact(leakedTavily)
        assertFalse(redactedTavily.contains("tvly-secretShouldNeverLeak98765"))
    }

    @Test
    fun `urdu system directive and safe token limits are enforced per model`() = runTest {
        val smallModelCap = GroqModels.computeSafeMaxTokens("llama-3.1-8b-instant", estimatedInputTokens = 7500)
        assertTrue(smallModelCap <= 1536)
        assertTrue(smallModelCap <= 8192 - 7500)
        assertTrue(smallModelCap >= 256)

        val largeModelCap = GroqModels.computeSafeMaxTokens("openai/gpt-oss-120b", estimatedInputTokens = 1000)
        assertEquals(2048, largeModelCap)

        val server = HttpServer.create(InetSocketAddress(0), 0)
        var capturedJson: JSONObject? = null
        server.createContext("/openai/v1/models") { ex ->
            respondJson(ex, 200, """{"data":[{"id":"llama-3.1-8b-instant"}]}""")
        }
        server.createContext("/openai/v1/chat/completions") { ex ->
            capturedJson = JSONObject(ex.requestBody.bufferedReader().readText())
            respondJson(
                ex,
                200,
                """{"id":"c1","model":"llama-3.1-8b-instant","choices":[{"index":0,"message":{"role":"assistant","content":"جی بالکل، میں حاضر ہوں۔"},"finish_reason":"stop"}]}"""
            )
        }
        server.start()

        try {
            val api = GroqApiService(baseUrl = "http://127.0.0.1:${server.address.port}/openai/v1")
            val hugeHistory = (1..20).map { idx ->
                MessageEntity(
                    id = idx.toLong(),
                    conversationId = 1L,
                    role = if (idx % 2 == 1) "user" else "assistant",
                    content = "Message #$idx " + "context ".repeat(250)
                )
            }
            val result = api.sendChatCompletion(
                settings = AppSettings(
                    groqApiKey = "gsk_test_key_valid_format_12345",
                    selectedModelId = "llama-3.1-8b-instant",
                    language = AssistantLanguage.URDU
                ),
                history = hugeHistory,
                currentUserPrompt = "مجھے پائتھون سکھائیں",
                currentImageDataUri = null
            )
            assertTrue(result is GroqResult.Success)
            val sent = capturedJson!!
            val systemPrompt = sent.getJSONArray("messages").getJSONObject(0).getString("content")
            assertTrue(systemPrompt.contains("اردو") || systemPrompt.contains("Urdu"))
            val maxTokensSent = sent.getInt("max_tokens")
            assertTrue(maxTokensSent in 256..1536)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `chat history persists across room database reopen and deletes cleanly`() = runTest {
        val dbFile = File(context.cacheDir, "test_zs_nexus_persistence_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        try {
            val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo1 = ChatRepository(db1.chatDao(), SettingsDataStore(context), GroqApiService())
            val cid = repo1.createConversation("Pakistan Tech Guide")
            repo1.saveUserMessage(cid, "Assalam o Alaikum", null)
            repo1.saveAssistantMessage(cid, "Walaikum Assalam! How can I help?", "openai/gpt-oss-120b")
            db1.close()

            val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val restoredConversations = db2.chatDao().observeConversations().first()
            assertEquals(1, restoredConversations.size)
            assertEquals("Pakistan Tech Guide", restoredConversations.first().title)

            val restoredMessages = db2.chatDao().getMessagesSnapshot(cid)
            assertEquals(2, restoredMessages.size)
            assertEquals("Assalam o Alaikum", restoredMessages[0].content)

            db2.chatDao().deleteConversation(cid)
            assertTrue(db2.chatDao().observeConversations().first().isEmpty())
            assertTrue(db2.chatDao().getMessagesSnapshot(cid).isEmpty())
            db2.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `voice controller handles unavailable speech recognizer cleanly without crash`() {
        val controller = VoiceController(context)
        var capturedError: String? = null
        controller.startListening(
            language = AssistantLanguage.URDU,
            unavailableMessage = "Custom speech unavailable message",
            onFinalResult = {},
            onError = { capturedError = it }
        )
        if (!controller.isSpeechRecognitionAvailable()) {
            assertEquals("Custom speech unavailable message", capturedError)
        }
        controller.stopListening()
        controller.release()
    }

    @Test
    fun `welcome screen hides language selector buttons and composer uses icon buttons plus disclaimer`() {
        composeRule.setContent {
            ZsNexusTheme {
                androidx.compose.foundation.layout.Column {
                    WelcomeScreen(
                        settings = AppSettings(language = AssistantLanguage.ENGLISH),
                        orbState = OrbState.IDLE,
                        rmsLevel = 0f,
                        onSelectPrompt = {},
                        onOpenSettings = {},
                        modifier = androidx.compose.ui.Modifier.weight(1f)
                    )
                    ChatComposer(
                        text = "",
                        onTextChange = {},
                        pendingImageDataUri = null,
                        isEncodingImage = false,
                        isGenerating = false,
                        isListening = false,
                        partialTranscript = "",
                        visionWarning = null,
                        onPickImage = {},
                        onRemoveImage = {},
                        onSwitchToVisionModel = {},
                        onToggleVoiceInput = {},
                        onSend = {},
                        language = AssistantLanguage.ENGLISH
                    )
                }
            }
        }
        composeRule.onNodeWithTag("welcome_lang_ur").assertDoesNotExist()
        composeRule.onNodeWithTag("welcome_lang_roman_ur").assertDoesNotExist()
        composeRule.onNodeWithTag("welcome_lang_en").assertDoesNotExist()

        composeRule.onNodeWithText("Bol Kar Poocho").assertDoesNotExist()
        composeRule.onNodeWithText("Attach Photo").assertDoesNotExist()
        composeRule.onNodeWithTag("attach_image_button").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_input_button").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_web_search_button").assertIsDisplayed()
        val micBounds = composeRule.onNodeWithTag("voice_input_button").fetchSemanticsNode().boundsInRoot
        val webBounds = composeRule.onNodeWithTag("toggle_web_search_button").fetchSemanticsNode().boundsInRoot
        assertTrue(webBounds.left >= micBounds.right)
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()
        composeRule.onNodeWithTag("send_message_button").assertIsDisplayed()
        composeRule.onNodeWithTag("composer_ai_disclaimer").assertIsDisplayed()
    }

    @Test
    fun `failed chat message shows retry button and triggers retry`() {
        var retried = false
        val errMsg = MessageEntity(
            id = 42L,
            conversationId = 1L,
            role = "assistant",
            content = "Network timeout: Groq API did not respond in time.",
            modelId = "openai/gpt-oss-120b",
            isError = true
        )
        composeRule.setContent {
            ZsNexusTheme {
                ChatMessageBubble(
                    message = errMsg,
                    isSpeakingThis = false,
                    onToggleSpeak = {},
                    onOpenSettings = {},
                    onRetry = { retried = true }
                )
            }
        }
        composeRule.onNodeWithTag("retry_message_42").assertIsDisplayed().performClick()
        assertTrue(retried)
    }

    @Test
    fun `sidebar delete conversation requires confirmation before deleting`() {
        var confirmedDeleteId: Long? = null
        val convo = ConversationEntity(id = 77L, title = "My Urdu Study Notes")
        composeRule.setContent {
            ZsNexusTheme {
                SidebarDrawerContent(
                    conversations = listOf(convo),
                    activeConversationId = 77L,
                    onNewChat = {},
                    onSelectConversation = {},
                    onRenameConversation = { _, _ -> },
                    onDeleteConversation = { confirmedDeleteId = it },
                    onClearAllHistory = {},
                    onOpenSettings = {},
                    onOpenAbout = {}
                )
            }
        }
        composeRule.onNodeWithTag("delete_conversation_77").performClick()
        composeRule.waitForIdle()
        assertNull(confirmedDeleteId)
        composeRule.onNodeWithText("Delete Conversation?").assertExists()
        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(77L, confirmedDeleteId)
    }

    @Test
    fun `settings validates api key saves, blocks unavailable model, and guards blank custom model`() {
        var selectedModel: String? = null
        var savedKey: String? = null
        var removedKeyCalled = false
        var customModelApplied: String? = null

        composeRule.setContent {
            ZsNexusTheme {
                SettingsScreen(
                    settings = AppSettings(
                        groqApiKey = "gsk_existingValidKeyForTests12345",
                        selectedModelId = "openai/gpt-oss-120b"
                    ),
                    connectionTestState = ConnectionTestState.Idle,
                    availableModels = listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b"),
                    isFetchingModels = false,
                    modelsFetchError = null,
                    onRefreshModels = {},
                    onBack = {},
                    onSaveApiKey = { savedKey = it },
                    onRemoveApiKey = { removedKeyCalled = true },
                    onTestConnection = {},
                    onSelectModel = { selectedModel = it },
                    onSaveCustomModel = { id, enabled -> if (enabled) customModelApplied = id },
                    onSelectLanguage = {},
                    onSelectTheme = {},
                    onToggleGlassmorphism = {},
                    onToggleAutoSpeak = {},
                    onVoiceRateChange = {},
                    onVoicePitchChange = {},
                    onTestVoice = {},
                    onToggleSaveHistory = {},
                    onClearChatHistory = {},
                    onClearAllLocalData = {}
                )
            }
        }

        // Unavailable model selection blocked
        composeRule.onNodeWithTag("model_option_llama-3.3-70b-versatile").performScrollTo().performClick()
        assertNull(selectedModel)

        // Blank custom model toggle shows error instead of saving empty ID
        composeRule.onNodeWithTag("custom_model_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("custom_model_error").performScrollTo().assertIsDisplayed()
        assertNull(customModelApplied)

        // Valid custom model applies cleanly
        composeRule.onNodeWithTag("custom_model_input").performScrollTo().performTextInput("qwen/qwen3-32b")
        composeRule.onNodeWithTag("apply_custom_model_button").performScrollTo().performClick()
        assertEquals("qwen/qwen3-32b", customModelApplied)

        // Save key & Remove key confirmation works
        composeRule.onNodeWithTag("save_api_settings_button").performScrollTo().performClick()
        assertEquals("gsk_existingValidKeyForTests12345", savedKey)

        composeRule.onNodeWithTag("remove_api_key_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Remove Saved API Key?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_remove_api_key_button").performClick()
        assertTrue(removedKeyCalled)
    }

    @Test
    fun `about screen shows ai disclaimer privacy policy terms and contact support`() {
        composeRule.setContent {
            ZsNexusTheme {
                AboutScreen(onBack = {})
            }
        }
        composeRule.onNodeWithText("About ZS Nexus AI").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("ZS Nexus AI").fetchSemanticsNodes().size >= 2)
        composeRule.onNodeWithText("Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ZS Empire").assertIsDisplayed()
        composeRule.onNodeWithTag("about_ai_disclaimer_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("about_privacy_policy_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("about_terms_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("about_contact_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Support Email: empirezain62@gmail.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_support_email_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Copied").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp-mdpi")
    fun `compact phone layout renders welcome screen and composer cleanly without crash`() {
        composeRule.setContent {
            ZsNexusTheme {
                androidx.compose.foundation.layout.Column {
                    WelcomeScreen(
                        settings = AppSettings(language = AssistantLanguage.URDU),
                        orbState = OrbState.IDLE,
                        rmsLevel = 0f,
                        onSelectPrompt = {},
                        onOpenSettings = {},
                        modifier = androidx.compose.ui.Modifier.weight(1f)
                    )
                    ChatComposer(
                        text = "السلام علیکم",
                        onTextChange = {},
                        pendingImageDataUri = null,
                        isEncodingImage = false,
                        isGenerating = false,
                        isListening = false,
                        partialTranscript = "",
                        visionWarning = null,
                        onPickImage = {},
                        onRemoveImage = {},
                        onSwitchToVisionModel = {},
                        onToggleVoiceInput = {},
                        onSend = {},
                        language = AssistantLanguage.URDU
                    )
                }
            }
        }
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()
        composeRule.onNodeWithTag("send_message_button").assertIsDisplayed()
    }

    @Test
    fun `tavily intent detection uses word boundaries and validates api keys`() {
        assertFalse(TavilyApiService.requiresLiveSearch("What is the capital of Pakistan?"))
        assertFalse(TavilyApiService.requiresLiveSearch("I don't know how loops work in Kotlin"))
        assertFalse(TavilyApiService.requiresLiveSearch("Explain HTML and CSS."))
        assertTrue(TavilyApiService.requiresLiveSearch("What are the latest breaking news in the United States today?"))

        assertNotNull(TavilyApiService.validateApiKeyFormat(""))
        assertNotNull(TavilyApiService.validateApiKeyFormat("invalid_key"))
        assertNull(TavilyApiService.validateApiKeyFormat("tvly-1234567890abcdef"))
    }

    @Test
    fun `settings screen allows saving tavily api key and toggling auto web search`() {
        var savedTavilyKey: String? = null
        var autoSearchToggled: Boolean? = null

        composeRule.setContent {
            ZsNexusTheme {
                SettingsScreen(
                    settings = AppSettings(autoWebSearchEnabled = true),
                    connectionTestState = ConnectionTestState.Idle,
                    availableModels = listOf("openai/gpt-oss-120b"),
                    isFetchingModels = false,
                    modelsFetchError = null,
                    onRefreshModels = {},
                    onBack = {},
                    onSaveApiKey = {},
                    onTestConnection = {},
                    onSelectModel = {},
                    onSaveCustomModel = { _, _ -> },
                    onSelectLanguage = {},
                    onSelectTheme = {},
                    onToggleGlassmorphism = {},
                    onToggleAutoSpeak = {},
                    onVoiceRateChange = {},
                    onVoicePitchChange = {},
                    onTestVoice = {},
                    onToggleSaveHistory = {},
                    onClearChatHistory = {},
                    onClearAllLocalData = {},
                    onSaveTavilyApiKey = { savedTavilyKey = it },
                    onToggleAutoWebSearch = { autoSearchToggled = it }
                )
            }
        }

        composeRule.onNodeWithTag("tavily_api_key_input").performScrollTo().performTextInput("tvly-testkey12345")
        composeRule.onNodeWithTag("save_tavily_key_button").performScrollTo().performClick()
        assertEquals("tvly-testkey12345", savedTavilyKey)

        composeRule.onNodeWithTag("auto_web_search_switch").performScrollTo().performClick()
        assertEquals(false, autoSearchToggled)
    }

    @Test
    fun `roman urdu system directive is sent properly to groq completions api`() = runTest {
        val server = HttpServer.create(InetSocketAddress(0), 0)
        var capturedSystemPrompt: String? = null
        server.createContext("/openai/v1/models") { ex ->
            respondJson(ex, 200, """{"data":[{"id":"llama-3.1-8b-instant"}]}""")
        }
        server.createContext("/openai/v1/chat/completions") { ex ->
            val json = JSONObject(ex.requestBody.bufferedReader().readText())
            capturedSystemPrompt = json.getJSONArray("messages").getJSONObject(0).getString("content")
            respondJson(
                ex,
                200,
                """{"id":"c2","model":"llama-3.1-8b-instant","choices":[{"index":0,"message":{"role":"assistant","content":"Ji bilkul, main Roman Urdu mein madad karne ke liye hazir hoon."},"finish_reason":"stop"}]}"""
            )
        }
        server.start()

        try {
            val api = GroqApiService(baseUrl = "http://127.0.0.1:${server.address.port}/openai/v1")
            val result = api.sendChatCompletion(
                settings = AppSettings(
                    groqApiKey = "gsk_test_key_valid_format_12345",
                    selectedModelId = "llama-3.1-8b-instant",
                    language = AssistantLanguage.ROMAN_URDU
                ),
                history = emptyList(),
                currentUserPrompt = "Mujhe Kotlin seekhna hai",
                currentImageDataUri = null
            )
            assertTrue(result is GroqResult.Success)
            assertTrue(capturedSystemPrompt.orEmpty().contains("Roman Urdu"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `code block line numbering parses lines accurately and copies clean code without line numbers`() {
        val raw = "fun greet(name: String) {\r\n\r\n    println(\"Hello \$name with a very long string for horizontal scrolling\")\r\n}\r\n"
        val parsed = parseCodeLinesForDisplay(raw)
        assertEquals(4, parsed.size)
        assertEquals(1, parsed[0].lineNumber)
        assertEquals("fun greet(name: String) {", parsed[0].content)
        assertEquals(2, parsed[1].lineNumber)
        assertEquals("", parsed[1].content)
        assertEquals(3, parsed[2].lineNumber)
        assertEquals(4, parsed[3].lineNumber)
        assertEquals("}", parsed[3].content)

        val clean = cleanCodeForCopy(raw)
        assertFalse(clean.startsWith("1"))
        assertTrue(clean.startsWith("fun greet(name: String) {"))

        val manyLines = (1..105).joinToString("\n") { "val x$it = $it" }
        val parsedMany = parseCodeLinesForDisplay(manyLines)
        assertEquals(105, parsedMany.size)
        assertEquals(105, parsedMany.last().lineNumber)
    }

    @Test
    fun `markdown code block renders line numbers and copy button excludes line numbers`() {
        var copiedText: String? = null
        val capturingClipboard = object : ClipboardManager {
            override fun setText(annotatedString: AnnotatedString) {
                copiedText = annotatedString.text
            }

            override fun getText(): AnnotatedString? = copiedText?.let { AnnotatedString(it) }
        }

        val markdown = """
            Here is sample Kotlin code:
            ```kotlin
            val a = 1

            println(a)
            ```
        """.trimIndent()

        composeRule.setContent {
            ZsNexusTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalClipboardManager provides capturingClipboard
                ) {
                    MarkdownRenderer(content = markdown)
                }
            }
        }

        composeRule.onNodeWithTag("code_line_numbers").assertIsDisplayed().assertTextContains("1\n2\n3")
        composeRule.onNodeWithTag("code_block_content").assertIsDisplayed().assertTextContains("val a = 1\n\nprintln(a)")
        composeRule.onNodeWithTag("copy_code_block_button").assertIsDisplayed().performClick()
        assertEquals("val a = 1\n\nprintln(a)", copiedText)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w900dp-h1280dp-xhdpi")
    fun `tablet layout renders welcome screen and composer cleanly`() {
        composeRule.setContent {
            ZsNexusTheme {
                androidx.compose.foundation.layout.Column {
                    WelcomeScreen(
                        settings = AppSettings(language = AssistantLanguage.ENGLISH),
                        orbState = OrbState.IDLE,
                        rmsLevel = 0f,
                        onSelectPrompt = {},
                        onOpenSettings = {},
                        modifier = androidx.compose.ui.Modifier.weight(1f)
                    )
                    ChatComposer(
                        text = "",
                        onTextChange = {},
                        pendingImageDataUri = null,
                        isEncodingImage = false,
                        isGenerating = false,
                        isListening = false,
                        partialTranscript = "",
                        visionWarning = null,
                        onPickImage = {},
                        onRemoveImage = {},
                        onSwitchToVisionModel = {},
                        onToggleVoiceInput = {},
                        onSend = {},
                        language = AssistantLanguage.ENGLISH
                    )
                }
            }
        }
        composeRule.onNodeWithTag("welcome_lang_ur").assertDoesNotExist()
        composeRule.onNodeWithTag("welcome_lang_roman_ur").assertDoesNotExist()
        composeRule.onNodeWithTag("welcome_lang_en").assertDoesNotExist()
        composeRule.onNodeWithTag("welcome_configure_api_button").assertIsDisplayed()
        composeRule.onNodeWithTag("suggested_prompt_0").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()
    }

    @Test
    fun `groq api service auto detects urdu, roman urdu, and english prompts regardless of app language`() {
        assertEquals(
            GroqApiService.PromptLanguageHint.URDU_SCRIPT,
            GroqApiService.detectPromptLanguageHint("آج موسم کیسا ہے؟")
        )
        assertEquals(
            GroqApiService.PromptLanguageHint.ROMAN_URDU,
            GroqApiService.detectPromptLanguageHint("Mujhe batao ke Android app kaise banate hain")
        )
        assertEquals(
            GroqApiService.PromptLanguageHint.AUTO,
            GroqApiService.detectPromptLanguageHint("Explain how Jetpack Compose works.")
        )
    }

    @Test
    fun `image encoder distinguishes video and image uris accurately`() {
        val sampleUri = android.net.Uri.parse("content://media/picker/0/com.android.providers.media.photopicker/media/42")
        assertTrue(com.example.data.repository.ImageEncoder.isVideoMimeTypeOrUri("video/mp4", sampleUri))
        assertFalse(com.example.data.repository.ImageEncoder.isVideoMimeTypeOrUri("image/jpeg", sampleUri))
        assertTrue(
            com.example.data.repository.ImageEncoder.isVideoMimeTypeOrUri(
                null,
                android.net.Uri.parse("file:///storage/emulated/0/Movies/clip.mp4")
            )
        )
        assertFalse(
            com.example.data.repository.ImageEncoder.isVideoMimeTypeOrUri(
                null,
                android.net.Uri.parse("file:///storage/emulated/0/Pictures/photo.jpg")
            )
        )
    }

    @Test
    fun `golden orb rotation timings stay ultra fast across idle and active states`() {
        val idlePrimary = com.example.ui.components.OrbRotationTimings.primaryOrbitDurationMs(OrbState.IDLE)
        val idleCounter = com.example.ui.components.OrbRotationTimings.counterOrbitDurationMs(OrbState.IDLE)
        val idleGyro = com.example.ui.components.OrbRotationTimings.gyroRingDurationMs(OrbState.IDLE)
        assertTrue(idlePrimary in 200..800)
        assertTrue(idleCounter < idlePrimary)
        assertTrue(idleGyro < idleCounter)

        val thinkingPrimary = com.example.ui.components.OrbRotationTimings.primaryOrbitDurationMs(OrbState.THINKING)
        val listeningPrimary = com.example.ui.components.OrbRotationTimings.primaryOrbitDurationMs(OrbState.LISTENING)
        val speakingPrimary = com.example.ui.components.OrbRotationTimings.primaryOrbitDurationMs(OrbState.SPEAKING)
        assertTrue(thinkingPrimary <= 450)
        assertTrue(listeningPrimary <= 450)
        assertTrue(speakingPrimary <= 500)
    }

    @Test
    fun `tavily caches repeated queries, stops after quota 429, and resets on key update`() = runTest {
        val hitCount = java.util.concurrent.atomic.AtomicInteger(0)
        val statusToReturn = java.util.concurrent.atomic.AtomicInteger(200)
        val server = HttpServer.create(InetSocketAddress(0), 0)
        server.createContext("/search") { ex ->
            hitCount.incrementAndGet()
            if (statusToReturn.get() == 200) {
                respondJson(
                    ex,
                    200,
                    """{"query":"weather lahore","results":[{"title":"Weather PK","url":"https://example.com/weather","content":"Sunny 28C"}]}"""
                )
            } else {
                respondJson(ex, statusToReturn.get(), """{"message":"Monthly credit limit reached"}""")
            }
        }
        server.start()

        try {
            val tavily = TavilyApiService(baseUrl = "http://127.0.0.1:${server.address.port}/search")
            val key1 = "tvly-cache-test-key-1"

            // Repeat identical query should hit cache after first network call
            val r1 = tavily.search(key1, "Weather Lahore today")
            val r2 = tavily.search(key1, "  weather   lahore today ")
            assertTrue(r1 is TavilyResult.Success)
            assertTrue(r2 is TavilyResult.Success)
            assertEquals(1, hitCount.get())

            // Quota 429 stops further network requests for same key until cleared
            statusToReturn.set(429)
            val q1 = tavily.search(key1, "Latest cricket score")
            val q2 = tavily.search(key1, "Current gold price")
            assertTrue(q1 is TavilyResult.Error && q1.isQuotaExhausted)
            assertTrue(q2 is TavilyResult.Error && q2.isQuotaExhausted)
            assertEquals(2, hitCount.get())

            // Updating/clearing quota allows searching again cleanly
            statusToReturn.set(200)
            tavily.clearQuotaAndCacheForKey(key1)
            val r3 = tavily.search(key1, "Current gold price")
            assertTrue(r3 is TavilyResult.Success)
            assertEquals(3, hitCount.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `persisted search sources survive room reopen and render clean chip titles`() = runTest {
        val dbFile = File(context.cacheDir, "test_zs_sources_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        val savedSources = listOf(
            SearchSource("BBC News", "https://www.bbc.com/news", "Live update"),
            SearchSource("Very Long Newspaper Article Headline Here", "https://example.org/news", "Snippet")
        )

        val loadedMessages = try {
            val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo1 = ChatRepository(db1.chatDao(), SettingsDataStore(context), GroqApiService())
            val cid = repo1.createConversation("World News")
            repo1.saveAssistantMessage(
                conversationId = cid,
                content = "Here is the update.",
                modelId = "openai/gpt-oss-120b",
                sources = savedSources
            )
            db1.close()

            val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val msgs = db2.chatDao().getMessagesSnapshot(cid)
            db2.close()
            msgs
        } finally {
            dbFile.delete()
        }

        assertEquals(1, loadedMessages.size)
        val decoded = SearchSourceCodec.decode(loadedMessages.first().sourcesJson)
        assertEquals(2, decoded.size)
        assertEquals("BBC News", decoded[0].title)

        composeRule.setContent {
            ZsNexusTheme {
                ChatMessageBubble(
                    message = loadedMessages.first(),
                    isSpeakingThis = false,
                    onToggleSpeak = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNodeWithText("[1] BBC News").assertIsDisplayed()
        composeRule.onNodeWithTag("source_link_${loadedMessages.first().id}_1").assertIsDisplayed()
    }

    @Test
    fun `unclosed trailing markdown code fence still renders line numbers`() {
        val truncatedMarkdown = "Code snippet:\n```kotlin\nval x = 10\nprintln(x)"
        composeRule.setContent {
            ZsNexusTheme {
                MarkdownRenderer(content = truncatedMarkdown)
            }
        }
        composeRule.onNodeWithTag("code_line_numbers").assertIsDisplayed().assertTextContains("1\n2")
        composeRule.onNodeWithTag("code_block_content").assertIsDisplayed().assertTextContains("val x = 10\nprintln(x)")
    }

    @Test
    fun `settings displays key helper links and remove tavily key action`() {
        var clearedTavily = false
        composeRule.setContent {
            ZsNexusTheme {
                SettingsScreen(
                    settings = AppSettings(
                        groqApiKey = "gsk_validSampleKeyForTestingOnly123456",
                        tavilyApiKey = "tvly-validSampleKey12345"
                    ),
                    connectionTestState = ConnectionTestState.Idle,
                    availableModels = listOf("openai/gpt-oss-120b"),
                    isFetchingModels = false,
                    modelsFetchError = null,
                    onRefreshModels = {},
                    onBack = {},
                    onSaveApiKey = {},
                    onTestConnection = {},
                    onSelectModel = {},
                    onSaveCustomModel = { _, _ -> },
                    onSelectLanguage = {},
                    onSelectTheme = {},
                    onToggleGlassmorphism = {},
                    onToggleAutoSpeak = {},
                    onVoiceRateChange = {},
                    onVoicePitchChange = {},
                    onTestVoice = {},
                    onToggleSaveHistory = {},
                    onClearChatHistory = {},
                    onClearAllLocalData = {},
                    onSaveTavilyApiKey = { if (it.isEmpty()) clearedTavily = true }
                )
            }
        }
        composeRule.onNodeWithTag("get_groq_key_link").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("get_tavily_key_link").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("remove_tavily_key_button").performScrollTo().performClick()
        assertTrue(clearedTavily)
    }

    @Test
    fun `gemini key validation, redaction, and image intent detection work accurately`() {
        assertNotNull(GeminiImageService.validateApiKeyFormat(""))
        assertNotNull(GeminiImageService.validateApiKeyFormat("YOUR_GEMINI_API_KEY"))
        assertNotNull(GeminiImageService.validateApiKeyFormat("AIza_with space_1234567890"))
        assertNotNull(GeminiImageService.validateApiKeyFormat("sk-not-a-gemini-key-1234567890"))
        assertNull(GeminiImageService.validateApiKeyFormat("AIzaSyDummyTestKeyFormatOnly123456"))

        val leakedGemini = "Request failed with AIzaSyDummyTestKeyFormatOnly123456 on x-goog-api-key"
        val redactedGemini = SecretRedactor.redact(leakedGemini)
        assertFalse(redactedGemini.contains("AIzaSyDummyTestKeyFormatOnly123456"))
        assertTrue(redactedGemini.contains("AIza[REDACTED]"))

        assertTrue(GeminiImageService.detectImageGenIntent("Generate an image of a golden falcon over mountains"))
        assertTrue(GeminiImageService.detectImageGenIntent("Ek cyberpunk sher ki tasveer banao"))
        assertTrue(GeminiImageService.detectImageGenIntent("شاہین کی تصویر بنائیں"))
        assertFalse(GeminiImageService.detectImageGenIntent("Explain how Kotlin coroutines work"))
    }

    @Test
    fun `gemini image service parses inlineData image and handles 403 and 429 cleanly`() = runTest {
        val statusCode = java.util.concurrent.atomic.AtomicInteger(200)
        var capturedApiKeyHeader: String? = null
        val fakePngBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
        val server = HttpServer.create(InetSocketAddress(0), 0)
        server.createContext("/v1beta/models/gemini-2.5-flash-image:generateContent") { ex ->
            capturedApiKeyHeader = ex.requestHeaders.getFirst("x-goog-api-key")
            when (statusCode.get()) {
                200 -> respondJson(
                    ex,
                    200,
                    """{"candidates":[{"content":{"parts":[{"text":"Golden nexus emblem"},{"inlineData":{"mimeType":"image/png","data":"$fakePngBase64"}}]},"finishReason":"STOP"}]}"""
                )
                403 -> respondJson(ex, 403, """{"error":{"message":"API key not valid."}}""")
                429 -> respondJson(ex, 429, """{"error":{"message":"Quota exceeded."}}""")
                else -> respondJson(ex, 500, """{"error":{"message":"Internal error"}}""")
            }
        }
        server.start()

        try {
            val service = GeminiImageService(
                baseUrl = "http://127.0.0.1:${server.address.port}/v1beta",
                fallbackModel = null
            )
            val testKey = "AIzaSyMockHeaderKeyVerification123456"
            val okRes = service.generateImage(testKey, "A golden falcon emblem")
            assertTrue(okRes is GeminiImageResult.Success)
            val success = okRes as GeminiImageResult.Success
            assertEquals(testKey, capturedApiKeyHeader)
            assertTrue(success.imageDataUri.startsWith("data:image/png;base64,"))
            assertEquals("Golden nexus emblem", success.caption)

            statusCode.set(403)
            val authErr = service.generateImage(testKey, "A golden falcon emblem")
            assertTrue(authErr is GeminiImageResult.Error && authErr.isAuthError)

            statusCode.set(429)
            val quotaErr = service.generateImage(testKey, "A golden falcon emblem")
            assertTrue(quotaErr is GeminiImageResult.Error && quotaErr.isQuotaExhausted)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `settings screen allows saving and removing gemini api key`() {
        var savedGeminiKey: String? = null
        var removedGeminiCalled = false

        composeRule.setContent {
            ZsNexusTheme {
                SettingsScreen(
                    settings = AppSettings(geminiApiKey = "AIzaSyExistingSavedKeyForUiTest12345"),
                    connectionTestState = ConnectionTestState.Idle,
                    availableModels = listOf("openai/gpt-oss-120b"),
                    isFetchingModels = false,
                    modelsFetchError = null,
                    onRefreshModels = {},
                    onBack = {},
                    onSaveApiKey = {},
                    onTestConnection = {},
                    onSelectModel = {},
                    onSaveCustomModel = { _, _ -> },
                    onSelectLanguage = {},
                    onSelectTheme = {},
                    onToggleGlassmorphism = {},
                    onToggleAutoSpeak = {},
                    onVoiceRateChange = {},
                    onVoicePitchChange = {},
                    onTestVoice = {},
                    onToggleSaveHistory = {},
                    onClearChatHistory = {},
                    onClearAllLocalData = {},
                    onSaveGeminiApiKey = {
                        if (it.isEmpty()) removedGeminiCalled = true else savedGeminiKey = it
                    }
                )
            }
        }

        composeRule.onNodeWithTag("get_gemini_key_link").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("gemini_api_key_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_gemini_key_button").performScrollTo().performClick()
        assertEquals("AIzaSyExistingSavedKeyForUiTest12345", savedGeminiKey)

        composeRule.onNodeWithTag("remove_gemini_key_button").performScrollTo().performClick()
        assertTrue(removedGeminiCalled)
    }

    @Test
    fun `assistant bubble renders persisted generated image and composer renders art mode toggle`() = runTest {
        val bmp = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.rgb(212, 175, 55))
        val baos = java.io.ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
        bmp.recycle()
        val dataUri = "data:image/png;base64," + android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)

        val dbFile = File(context.cacheDir, "test_zs_generated_image_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()
        val loadedMsg = try {
            val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo = ChatRepository(db1.chatDao(), SettingsDataStore(context), GroqApiService())
            val cid = repo.createConversation("Golden Art")
            repo.saveAssistantMessage(
                conversationId = cid,
                content = "Generated your artwork.",
                modelId = GeminiImageService.PRIMARY_IMAGE_MODEL,
                imageDataUri = dataUri
            )
            db1.close()

            val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val msg = db2.chatDao().getMessagesSnapshot(cid).first()
            db2.close()
            msg
        } finally {
            dbFile.delete()
        }

        var artToggled = false
        composeRule.setContent {
            ZsNexusTheme {
                androidx.compose.foundation.layout.Column {
                    ChatMessageBubble(
                        message = loadedMsg,
                        isSpeakingThis = false,
                        onToggleSpeak = {},
                        onOpenSettings = {}
                    )
                    ChatComposer(
                        text = "",
                        onTextChange = {},
                        pendingImageDataUri = null,
                        isEncodingImage = false,
                        isGenerating = false,
                        isListening = false,
                        partialTranscript = "",
                        visionWarning = null,
                        isImageGenMode = true,
                        onPickImage = {},
                        onRemoveImage = {},
                        onSwitchToVisionModel = {},
                        onToggleVoiceInput = {},
                        onToggleImageGenMode = { artToggled = true },
                        onSend = {},
                        language = AssistantLanguage.ENGLISH
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule
                .onAllNodes(androidx.compose.ui.test.hasTestTag("generated_image_${loadedMsg.id}"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        val imgNode = composeRule.onNodeWithTag("generated_image_${loadedMsg.id}")
        val bounds = imgNode.fetchSemanticsNode().boundsInRoot
        assertTrue("Expected non-empty image bounds, got $bounds", bounds.width > 0f && bounds.height > 0f)
        imgNode.assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_image_gen_button").assertIsDisplayed().performClick()
        assertTrue(artToggled)
    }

    private fun respondJson(exchange: HttpExchange, statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}

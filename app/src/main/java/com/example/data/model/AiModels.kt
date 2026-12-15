package com.example.data.model

enum class ThemePreset(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    OBSIDIAN_GOLD("obsidian_gold", "Obsidian Gold", "Classic #080807 & Royal Gold"),
    CHAMPAGNE_NOIR("champagne_noir", "Champagne Noir", "Warm Bronze-Gold & Deep Charcoal"),
    IMPERIAL_AMBER("imperial_amber", "Imperial Amber", "Luminous Amber & Midnight Onyx"),
    ROYAL_IVORY("royal_ivory", "Royal Ivory", "Warm Alabaster Light & Burnished Gold");

    companion object {
        fun fromId(id: String?): ThemePreset =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN_GOLD
    }
}

enum class AssistantLanguage(
    val id: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocaleTag: String,
    val isRtl: Boolean
) {
    URDU("ur", "Urdu", "اردو", "ur-PK", true),
    ROMAN_URDU("roman_ur", "Roman Urdu", "Roman Urdu", "ur-PK", false),
    ENGLISH("en", "English", "English", "en-US", false);

    companion object {
        val primaryOptions: List<AssistantLanguage> = listOf(URDU, ROMAN_URDU, ENGLISH)

        fun fromId(id: String?): AssistantLanguage =
            when (id) {
                URDU.id -> URDU
                ROMAN_URDU.id -> ROMAN_URDU
                else -> ENGLISH
            }
    }
}

data class GroqModel(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String,
    val supportsVision: Boolean,
    val contextWindowTokens: Int = 32768,
    val maxSafeOutputTokens: Int = 2048,
    val recommendedReplacementId: String? = null
)

object GroqModels {
    const val defaultModelId = "openai/gpt-oss-120b"
    const val defaultVisionModelId = "qwen/qwen3.8-27b"

    val catalog: List<GroqModel> = listOf(
        GroqModel(
            id = "openai/gpt-oss-120b",
            displayName = "GPT-OSS 120B",
            badge = "OPENAI OSS",
            description = "High-performance active flagship reasoning & multilingual model.",
            supportsVision = false,
            contextWindowTokens = 131072,
            maxSafeOutputTokens = 2048
        ),
        GroqModel(
            id = "openai/gpt-oss-20b",
            displayName = "GPT-OSS 20B",
            badge = "FAST",
            description = "Lightweight active open-weights model for ultra-fast responses.",
            supportsVision = false,
            contextWindowTokens = 131072,
            maxSafeOutputTokens = 2048
        ),
        GroqModel(
            id = "llama-3.3-70b-versatile",
            displayName = "Llama 3.3 70B Versatile",
            badge = "LLAMA 3.3",
            description = "Balanced reasoning, coding, and Urdu & English prose (account-dependent).",
            supportsVision = false,
            contextWindowTokens = 32768,
            maxSafeOutputTokens = 2048,
            recommendedReplacementId = "openai/gpt-oss-120b"
        ),
        GroqModel(
            id = "llama-3.1-8b-instant",
            displayName = "Llama 3.1 8B Instant",
            badge = "LLAMA 3.1",
            description = "Rapid conversation and voice chat (account-dependent).",
            supportsVision = false,
            contextWindowTokens = 8192,
            maxSafeOutputTokens = 1536,
            recommendedReplacementId = "openai/gpt-oss-20b"
        ),
        GroqModel(
            id = "qwen/qwen3.8-27b",
            displayName = "Qwen 3.8 27B",
            badge = "VISION",
            description = "Multimodal vision & reasoning model for images, coding, and Urdu/English.",
            supportsVision = true,
            contextWindowTokens = 131072,
            maxSafeOutputTokens = 2048
        )
    )

    fun findById(id: String): GroqModel? = catalog.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }

    /**
     * Ensures a display name is never accidentally sent as a Groq model ID.
     */
    fun sanitizeModelId(rawIdOrName: String): String {
        val trimmed = rawIdOrName.trim()
        if (trimmed.isEmpty()) return defaultModelId
        val byId = catalog.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
        if (byId != null) return byId.id
        val byDisplayName = catalog.firstOrNull { it.displayName.equals(trimmed, ignoreCase = true) }
        if (byDisplayName != null) return byDisplayName.id
        return trimmed
    }

    /**
     * Computes a safe max_tokens request cap that stays within the selected model's
     * context window and provider limits after reserving space for input/history tokens.
     */
    fun computeSafeMaxTokens(modelId: String, estimatedInputTokens: Int): Int {
        val known = findById(sanitizeModelId(modelId))
        val contextLimit = known?.contextWindowTokens ?: 8192
        val outputCap = known?.maxSafeOutputTokens ?: 1536
        val remaining = (contextLimit - estimatedInputTokens - 128).coerceAtLeast(256)
        return minOf(outputCap, remaining).coerceIn(256, outputCap)
    }

    fun recommendedReplacementFor(modelId: String): String? {
        val normalized = sanitizeModelId(modelId)
        val fromCatalog = findById(normalized)?.recommendedReplacementId
        if (fromCatalog != null) return fromCatalog
        val lower = normalized.lowercase()
        return when {
            lower.contains("llama-3.1-8b") -> "openai/gpt-oss-20b"
            lower.contains("llama-3.3-70b") || lower.contains("llama-3") -> "openai/gpt-oss-120b"
            else -> null
        }
    }

    fun supportsVision(modelId: String): Boolean {
        val normalized = sanitizeModelId(modelId)
        val known = findById(normalized)
        if (known != null) return known.supportsVision
        val lower = normalized.lowercase()
        return lower.contains("vision") ||
            lower.contains("qwen3.8") ||
            lower.contains("llama-4") ||
            lower.contains("scout") ||
            lower.contains("maverick") ||
            lower.contains("pixtral") ||
            lower.contains("llava")
    }
}

data class AppSettings(
    val groqApiKey: String = "",
    val tavilyApiKey: String = "",
    val geminiApiKey: String = "",
    val autoWebSearchEnabled: Boolean = true,
    val selectedModelId: String = GroqModels.defaultModelId,
    val customModelId: String = "",
    val useCustomModel: Boolean = false,
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val themePreset: ThemePreset = ThemePreset.OBSIDIAN_GOLD,
    val glassmorphismEnabled: Boolean = true,
    val autoSpeakResponses: Boolean = false,
    val voiceRate: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val saveChatHistory: Boolean = true
) {
    val activeModelId: String
        get() {
            val raw = if (useCustomModel && customModelId.isNotBlank()) {
                customModelId
            } else {
                selectedModelId
            }
            return GroqModels.sanitizeModelId(raw)
        }

    val isConfigured: Boolean
        get() = groqApiKey.isNotBlank()

    val isGeminiConfigured: Boolean
        get() = geminiApiKey.isNotBlank()
}

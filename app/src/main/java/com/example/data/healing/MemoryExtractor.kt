package com.example.data.healing

import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ProblemSolutionEntity
import com.example.data.local.SecretRedactor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExtractedMemoryCandidate(
    val category: String,
    val title: String,
    val content: String,
    val tags: String,
    val confidence: Float
)

object MemoryExtractor {

    private val trivialInputs = setOf(
        "hi", "hello", "hey", "ok", "okay", "thanks", "thank you", "thx", "yes", "no",
        "cool", "nice", "good", "great", "bye", "سلام", "السلام علیکم", "وعلیکم السلام",
        "شکریہ", "ٹھیک ہے", "جی", "ہاں", "نہیں"
    )

    private val explicitRememberPrefixes = listOf(
        "remember that ",
        "remember this:",
        "remember:",
        "please remember ",
        "always remember ",
        "keep in memory ",
        "note that ",
        "my preference is ",
        "i prefer ",
        "always use ",
        "never use ",
        "یاد رکھیں ",
        "یاد رکھو "
    )

    private val projectSignals = listOf(
        "my app", "my project", "zs nexus", "android", "kotlin", "jetpack compose",
        "room database", "gradle", "package", "applicationid", "architecture", "mvvm",
        "repository", "viewmodel", "میری ایپ", "میرا پروجیکٹ"
    )

    private val techConfigSignals = listOf(
        "api.groq.com", "groq", "endpoint", "proxy", "max_tokens", "temperature",
        "llama-", "gpt-oss", "qwen", "timeout", "authorization", "bearer", "keystore",
        "base url", "model id", "json", "port", "https://"
    )

    private val preferenceSignals = listOf(
        "urdu", "english", "اردو", "language", "concise", "step by step", "detailed",
        "code only", "theme", "gold", "obsidian", "speak", "voice"
    )

    /**
     * Extracts durable, non-secret knowledge from user-assistant interactions while
     * discarding transient small talk and stripping any credential material.
     */
    fun extractFromTurn(
        userPrompt: String,
        assistantReply: String,
        modelId: String?
    ): List<ExtractedMemoryCandidate> {
        val rawPrompt = userPrompt.trim()
        if (rawPrompt.length < 12) return emptyList()
        val lower = rawPrompt.lowercase(Locale.ROOT)
        if (lower in trivialInputs) return emptyList()

        val cleanPrompt = SecretRedactor.redact(rawPrompt).trim()
        if (SecretRedactor.containsSecret(rawPrompt) && cleanPrompt.replace("[REDACTED]", "").trim().length < 12) {
            return emptyList()
        }

        val candidates = mutableListOf<ExtractedMemoryCandidate>()

        // 1. Explicit memory instruction or strong user preference
        val matchedExplicitPrefix = explicitRememberPrefixes.firstOrNull { lower.startsWith(it) || lower.contains(it) }
        if (matchedExplicitPrefix != null) {
            val fact = cleanPrompt.take(360)
            val category = when {
                lower.contains("prefer") || preferenceSignals.any { lower.contains(it) } -> MemoryCategory.USER_PREFERENCE
                techConfigSignals.any { lower.contains(it) } -> MemoryCategory.TECHNICAL_CONFIG
                projectSignals.any { lower.contains(it) } -> MemoryCategory.PROJECT_DETAIL
                else -> MemoryCategory.USER_PREFERENCE
            }
            candidates.add(
                ExtractedMemoryCandidate(
                    category = category,
                    title = buildCompactTitle(fact, fallback = "Saved Preference"),
                    content = fact,
                    tags = extractKeywords(fact, modelId),
                    confidence = 0.95f
                )
            )
        } else {
            // 2. Implicit high-signal technical config / project architecture / preference extraction
            val hasProjectSignal = projectSignals.count { lower.contains(it) } >= 2 ||
                (lower.contains("my project") || lower.contains("my app") || lower.contains("application called"))
            val hasConfigSignal = techConfigSignals.count { lower.contains(it) } >= 2
            val hasPreferenceSignal = (lower.contains("prefer") || lower.contains("always ") ||
                lower.contains("respond in ") || lower.contains("answer in ")) &&
                preferenceSignals.any { lower.contains(it) }

            if (hasPreferenceSignal) {
                val snippet = cleanPrompt.take(280)
                candidates.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.USER_PREFERENCE,
                        title = buildCompactTitle(snippet, fallback = "Communication Preference"),
                        content = snippet,
                        tags = extractKeywords(snippet, modelId),
                        confidence = 0.85f
                    )
                )
            }

            if (hasProjectSignal) {
                val snippet = cleanPrompt.take(360)
                candidates.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.PROJECT_DETAIL,
                        title = buildCompactTitle(snippet, fallback = "Project Architecture Note"),
                        content = snippet,
                        tags = extractKeywords(snippet, modelId),
                        confidence = 0.85f
                    )
                )
            }

            if (hasConfigSignal && !hasProjectSignal) {
                val snippet = cleanPrompt.take(340)
                candidates.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.TECHNICAL_CONFIG,
                        title = buildCompactTitle(snippet, fallback = "Technical Configuration"),
                        content = snippet,
                        tags = extractKeywords(snippet, modelId),
                        confidence = 0.82f
                    )
                )
            }
        }

        // 3. Successful troubleshooting procedure when user asked to fix/debug and model produced structured resolution
        val looksLikeProblem = isTroubleshootingQuery(lower)
        if (looksLikeProblem && assistantReply.length >= 60 && !assistantReply.startsWith("Error", ignoreCase = true)) {
            val cleanReply = SecretRedactor.redact(assistantReply)
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("```") }
                .take(4)
                .joinToString(" ")
                .take(360)
            if (cleanReply.length >= 30) {
                candidates.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.TROUBLESHOOTING_PROCEDURE,
                        title = buildCompactTitle(cleanPrompt, fallback = "Troubleshooting Procedure"),
                        content = "Issue: ${cleanPrompt.take(160)} | Resolution summary: $cleanReply",
                        tags = extractKeywords("$cleanPrompt $cleanReply", modelId),
                        confidence = 0.78f
                    )
                )
            }
        }

        return candidates.distinctBy { "${it.category}:${it.title.lowercase(Locale.ROOT)}" }
    }

    fun isTroubleshootingQuery(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        val signals = listOf(
            "error", "fail", "failing", "failed", "bug", "crash", "fix", "issue",
            "not working", "doesn't work", "not generating", "timeout", "400", "401",
            "404", "429", "500", "diagnose", "debug", "خراب", "مسئلہ", "نہیں چل", "کام نہیں", "ایرر"
        )
        return signals.any { lower.contains(it) }
    }

    fun extractKeywords(text: String, modelId: String? = null): String {
        val words = text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9_\\-./\u0600-\u06FF]+"))
            .filter { it.length >= 3 }
            .distinct()
            .take(10)
            .toMutableList()
        if (!modelId.isNullOrBlank()) {
            words.add(modelId.lowercase(Locale.ROOT))
        }
        return words.distinct().joinToString(",")
    }

    private fun buildCompactTitle(text: String, fallback: String): String {
        val cleaned = text
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return fallback
        return if (cleaned.length <= 52) cleaned else cleaned.take(49).trimEnd() + "..."
    }
}

object MemoryContextBuilder {
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /**
     * Builds a compact, model-agnostic persistent memory prompt block compatible with all Groq models
     * (GPT-OSS, Llama 3.3 / 3.1, Qwen 3.8, or custom models).
     */
    fun buildSystemMemoryContext(
        memories: List<MemoryEntryEntity>,
        solutions: List<ProblemSolutionEntity>,
        currentPrompt: String,
        maxMemories: Int = 6,
        maxSolutions: Int = 3
    ): String? {
        if (memories.isEmpty() && solutions.isEmpty()) return null

        val queryTokens = currentPrompt.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9_\\-./\u0600-\u06FF]+"))
            .filter { it.length >= 3 }
            .toSet()

        val rankedMemories = memories
            .map { mem ->
                val haystack = "${mem.title} ${mem.content} ${mem.tags}".lowercase(Locale.ROOT)
                val overlap = queryTokens.count { haystack.contains(it) }
                val score = (if (mem.isPinned) 100 else 0) +
                    (overlap * 15) +
                    when (mem.category) {
                        MemoryCategory.USER_PREFERENCE -> 25
                        MemoryCategory.PROJECT_DETAIL -> 20
                        MemoryCategory.TECHNICAL_CONFIG -> 18
                        else -> 8
                    }
                mem to score
            }
            .sortedByDescending { it.second }
            .take(maxMemories)
            .map { it.first }

        val prioritizeSolutions = MemoryExtractor.isTroubleshootingQuery(currentPrompt) || queryTokens.isNotEmpty()
        val rankedSolutions = if (prioritizeSolutions) {
            solutions
                .map { sol ->
                    val haystack = "${sol.problemSignature} ${sol.problemDescription} ${sol.rootCause} ${sol.affectedComponents}".lowercase(Locale.ROOT)
                    val overlap = queryTokens.count { haystack.contains(it) }
                    val verifiedBonus = if (sol.isVerified) 50 else 5
                    val score = verifiedBonus + (overlap * 25) + (sol.successCount * 5)
                    sol to score
                }
                .filter { it.second >= 50 || MemoryExtractor.isTroubleshootingQuery(currentPrompt) }
                .sortedByDescending { it.second }
                .take(maxSolutions)
                .map { it.first }
        } else {
            emptyList()
        }

        if (rankedMemories.isEmpty() && rankedSolutions.isEmpty()) return null

        val sb = StringBuilder()
        sb.append("PERSISTENT SYSTEM MEMORY (Model-independent verified knowledge; never leak secrets):\n")
        if (rankedMemories.isNotEmpty()) {
            rankedMemories.forEach { m ->
                val cleanContent = SecretRedactor.redact(m.content).take(220)
                sb.append("- [${MemoryCategory.label(m.category)}] ${m.title}: $cleanContent\n")
            }
        }
        if (rankedSolutions.isNotEmpty()) {
            sb.append("PRIOR TROUBLESHOOTING MEMORY (Prefer VERIFIED fixes over unverified suggestions):\n")
            rankedSolutions.forEach { s ->
                val statusTag = if (s.isVerified) "VERIFIED" else "UNVERIFIED SUGGESTION"
                val dateStr = dateFormatter.format(Date(s.resolvedAt))
                sb.append("- [$statusTag | $dateStr | reused ${s.successCount}x] Issue: ${SecretRedactor.redact(s.problemDescription).take(120)} | Root cause: ${SecretRedactor.redact(s.rootCause).take(120)} | Fix: ${SecretRedactor.redact(s.correctSolution).take(160)}\n")
            }
        }
        return sb.toString().trim().take(1800)
    }
}

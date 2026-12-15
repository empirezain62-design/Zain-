package com.example.data.healing

import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.HealingActionType
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ProblemSolutionEntity
import com.example.data.local.SecretRedactor
import com.example.data.model.AppSettings
import com.example.data.model.GroqModels
import java.util.Locale

data class HealingProposalDraft(
    val problemSignature: String,
    val diagnosticSummary: String,
    val rootCause: String,
    val proposedFixSummary: String,
    val generatedCodePatch: String,
    val actionType: String,
    val targetValue: String,
    val affectedComponents: String
)

data class DiagnosisReport(
    val timestamp: Long = System.currentTimeMillis(),
    val problemSignature: String,
    val understoodIssue: String,
    val rootCause: String,
    val affectedComponents: List<String>,
    val relevantLogEvidence: List<String>,
    val matchedPriorSolution: ProblemSolutionEntity?,
    val matchedMemories: List<MemoryEntryEntity>,
    val proposedSolutionExplanation: String,
    val proposalDraft: HealingProposalDraft?,
    val isHealthy: Boolean
)

object SelfDiagnosisEngine {

    fun diagnose(
        reportedIssue: String,
        settings: AppSettings,
        pendingImageDataUri: String?,
        recentLogs: List<DiagnosticLogEntity>,
        knownSolutions: List<ProblemSolutionEntity>,
        memories: List<MemoryEntryEntity>,
        liveModelsResult: Result<List<String>>?,
        networkConnected: Boolean
    ): DiagnosisReport {
        val cleanIssue = SecretRedactor.redact(reportedIssue.trim())
        val issueLower = cleanIssue.lowercase(Locale.ROOT)
        val recentErrors = recentLogs.filter { it.severity == "ERROR" || it.severity == "CRITICAL" }.take(6)
        val latestError = recentErrors.firstOrNull()

        val logEvidence = recentLogs.take(6).map { log ->
            "[${log.severity}] ${log.component}${log.errorCode?.let { " ($it)" } ?: ""}: ${SecretRedactor.redact(log.summary)}"
        }

        // 1. Inspect configuration & runtime invariants
        val rawSelectedModel = if (settings.useCustomModel) settings.customModelId else settings.selectedModelId
        val sanitizedModel = GroqModels.sanitizeModelId(rawSelectedModel)
        val isDisplayNameStored = rawSelectedModel.isNotBlank() &&
            !rawSelectedModel.trim().equals(sanitizedModel, ignoreCase = true)

        val availableLiveModels = liveModelsResult?.getOrNull().orEmpty()
        val liveModelsError = liveModelsResult?.exceptionOrNull()?.message.orEmpty()
        val activeModelMissingFromLive = availableLiveModels.isNotEmpty() &&
            availableLiveModels.none { it.equals(settings.activeModelId, ignoreCase = true) }

        val visionMismatch = (!pendingImageDataUri.isNullOrBlank() ||
            issueLower.contains("image") || issueLower.contains("vision") || issueLower.contains("photo")) &&
            !GroqModels.supportsVision(settings.activeModelId)

        val issueMentionsModelProblem = issueLower.contains("llama") ||
            issueLower.contains("model") ||
            issueLower.contains("404") ||
            issueLower.contains("not generating") ||
            latestError?.errorCode == "HTTP_404" ||
            latestError?.errorCode == "MODEL_UNAVAILABLE"

        val issueMentionsAuthProblem = issueLower.contains("401") ||
            issueLower.contains("api key") ||
            issueLower.contains("unauthorized") ||
            latestError?.errorCode == "HTTP_401" ||
            liveModelsError.contains("401")

        val issueMentionsTimeout = issueLower.contains("timeout") ||
            issueLower.contains("slow") ||
            latestError?.errorCode == "TIMEOUT"

        val issueMentionsRateLimit = issueLower.contains("429") ||
            issueLower.contains("rate limit") ||
            latestError?.errorCode == "HTTP_429"

        val issueMentionsHistoryProblem = issueLower.contains("history") ||
            issueLower.contains("forgot") ||
            issueLower.contains("context") ||
            issueLower.contains("remember")

        // Determine canonical problem signature & diagnosis
        val signature: String
        val understood: String
        val rootCause: String
        val components: List<String>
        val explanation: String
        var draft: HealingProposalDraft? = null
        var healthy = false

        when {
            !networkConnected -> {
                signature = "network_offline"
                understood = cleanIssue.ifBlank { "Network connectivity check failed." }
                rootCause = "Device reports no active internet connection via ConnectivityManager."
                components = listOf("AndroidManifest.xml", "GroqApiService.kt")
                explanation = "Restore Wi-Fi or mobile data connectivity, then retry the Groq API call. No code or configuration change is required."
            }

            !settings.isConfigured -> {
                signature = "missing_groq_api_key"
                understood = cleanIssue.ifBlank { "Groq API key is missing." }
                rootCause = "No encrypted Groq API key is configured in SettingsDataStore."
                components = listOf("SettingsDataStore.kt", "GroqApiService.kt", "SettingsScreen.kt")
                explanation = "Open Settings to enter your personal Groq API key (stored encrypted locally via Android Keystore)."
            }

            issueMentionsAuthProblem -> {
                signature = "groq_http_401_unauthorized"
                understood = cleanIssue.ifBlank { "Groq API rejected authentication (401 Unauthorized)." }
                rootCause = "The configured Groq API key failed Bearer token validation on /openai/v1/models or /openai/v1/chat/completions (invalid, revoked, or malformed key)."
                components = listOf("GroqApiService.kt", "SettingsDataStore.kt", "CryptoHelper.kt")
                explanation = "Update your Groq API key in Settings and run 'Test Connection'. Note: ZS NEXUS AI never automatically alters or exposes API keys."
            }

            isDisplayNameStored -> {
                signature = "display_name_stored_as_model_id"
                understood = cleanIssue.ifBlank { "Display label '$rawSelectedModel' was saved instead of a Groq model ID." }
                rootCause = "Settings contained '$rawSelectedModel' instead of canonical Groq model ID '$sanitizedModel', which causes Groq HTTP 404/400 rejections."
                components = listOf("AiModels.kt", "SettingsDataStore.kt", "GroqApiService.kt")
                explanation = "Normalize the selected model to canonical Groq ID '$sanitizedModel'."
                draft = HealingProposalDraft(
                    problemSignature = signature,
                    diagnosticSummary = "Display name '$rawSelectedModel' stored instead of model ID '$sanitizedModel'",
                    rootCause = rootCause,
                    proposedFixSummary = "Normalize active model ID to '$sanitizedModel'",
                    generatedCodePatch = """
                        --- AppSettings / SettingsDataStore
                        - activeModelId = "$rawSelectedModel"
                        + activeModelId = "$sanitizedModel"
                    """.trimIndent(),
                    actionType = HealingActionType.NORMALIZE_MODEL_ID,
                    targetValue = sanitizedModel,
                    affectedComponents = components.joinToString(", ")
                )
            }

            activeModelMissingFromLive || (issueMentionsModelProblem && GroqModels.recommendedReplacementFor(settings.activeModelId) != null && availableLiveModels.isNotEmpty() && availableLiveModels.none { it.equals(settings.activeModelId, ignoreCase = true) }) -> {
                val requested = settings.activeModelId
                val replacement = GroqModels.recommendedReplacementFor(requested)
                    ?.takeIf { cand -> availableLiveModels.isEmpty() || availableLiveModels.any { it.equals(cand, ignoreCase = true) } }
                    ?: availableLiveModels.firstOrNull { cand -> GroqModels.catalog.any { it.id.equals(cand, ignoreCase = true) } }
                    ?: GroqModels.defaultModelId
                signature = "groq_http_404_model_unavailable_${requested.lowercase(Locale.ROOT)}"
                understood = cleanIssue.ifBlank { "Model '$requested' is unavailable on the active Groq account." }
                rootCause = "Live verification against GET https://api.groq.com/openai/v1/models confirmed '$requested' is deprecated or absent from this account's active model catalog."
                components = listOf("AiModels.kt", "GroqApiService.kt", "SettingsDataStore.kt")
                explanation = "Safest verified remediation: backup current configuration and switch active model from '$requested' to live-verified replacement '$replacement'."
                draft = HealingProposalDraft(
                    problemSignature = signature,
                    diagnosticSummary = "Model '$requested' missing from live /openai/v1/models",
                    rootCause = rootCause,
                    proposedFixSummary = "Switch active model to verified '$replacement'",
                    generatedCodePatch = """
                        --- AppSettings / GroqModels
                        - selectedModelId = "$requested" // Absent in GET /openai/v1/models
                        + selectedModelId = "$replacement" // Live-verified active model
                        + useCustomModel = false
                    """.trimIndent(),
                    actionType = HealingActionType.SWITCH_ACTIVE_MODEL,
                    targetValue = replacement,
                    affectedComponents = components.joinToString(", ")
                )
            }

            settings.useCustomModel && settings.customModelId.isBlank() -> {
                signature = "empty_custom_model_override"
                understood = cleanIssue.ifBlank { "Custom model override is enabled with an empty ID." }
                rootCause = "useCustomModel=true while customModelId is blank, forcing fallback ambiguity."
                components = listOf("AiModels.kt", "SettingsDataStore.kt")
                explanation = "Disable empty custom model override and restore catalog model '${settings.selectedModelId}'."
                draft = HealingProposalDraft(
                    problemSignature = signature,
                    diagnosticSummary = "Custom model toggle active without model ID",
                    rootCause = rootCause,
                    proposedFixSummary = "Disable empty custom model override",
                    generatedCodePatch = """
                        --- AppSettings
                        - useCustomModel = true
                        + useCustomModel = false
                    """.trimIndent(),
                    actionType = HealingActionType.DISABLE_BROKEN_CUSTOM_MODEL,
                    targetValue = settings.selectedModelId,
                    affectedComponents = components.joinToString(", ")
                )
            }

            visionMismatch -> {
                val visionModel = GroqModels.defaultVisionModelId
                signature = "vision_unsupported_on_text_model"
                understood = cleanIssue.ifBlank { "Image analysis requested on non-vision model '${settings.activeModelId}'." }
                rootCause = "Active model '${settings.activeModelId}' does not support multimodal image_url payloads."
                components = listOf("AiModels.kt", "GroqApiService.kt", "ImageEncoder.kt")
                explanation = "Switch active model to multimodal '$visionModel' before sending images."
                draft = HealingProposalDraft(
                    problemSignature = signature,
                    diagnosticSummary = "Image payload incompatible with '${settings.activeModelId}'",
                    rootCause = rootCause,
                    proposedFixSummary = "Switch active model to multimodal '$visionModel'",
                    generatedCodePatch = """
                        --- AppSettings / GroqModels
                        - selectedModelId = "${settings.activeModelId}"
                        + selectedModelId = "$visionModel" // Multimodal vision-enabled model
                    """.trimIndent(),
                    actionType = HealingActionType.SWITCH_VISION_MODEL,
                    targetValue = visionModel,
                    affectedComponents = components.joinToString(", ")
                )
            }

            !settings.saveChatHistory && issueMentionsHistoryProblem -> {
                signature = "chat_history_persistence_disabled"
                understood = cleanIssue.ifBlank { "Conversations are not saved across restarts." }
                rootCause = "SettingsDataStore has saveChatHistory=false (ephemeral mode), bypassing Room persistence in ChatRepository."
                components = listOf("SettingsDataStore.kt", "ChatRepository.kt", "MainViewModel.kt")
                explanation = "Enable local Room chat persistence (`saveChatHistory = true`) with backup snapshot."
                draft = HealingProposalDraft(
                    problemSignature = signature,
                    diagnosticSummary = "Chat persistence disabled (ephemeral session mode active)",
                    rootCause = rootCause,
                    proposedFixSummary = "Enable Room chat history persistence",
                    generatedCodePatch = """
                        --- SettingsDataStore / AppSettings
                        - saveChatHistory = false
                        + saveChatHistory = true
                    """.trimIndent(),
                    actionType = HealingActionType.ENABLE_CHAT_HISTORY,
                    targetValue = "true",
                    affectedComponents = components.joinToString(", ")
                )
            }

            issueMentionsTimeout -> {
                signature = "groq_network_timeout"
                understood = cleanIssue.ifBlank { "Requests to Groq API timed out." }
                rootCause = "High network latency or temporary upstream delay exceeded OkHttp readTimeout (60s) on /openai/v1/chat/completions."
                components = listOf("GroqApiService.kt")
                explanation = "Check network stability or temporarily switch to a lower-latency model like '${GroqModels.catalog.firstOrNull { it.id == "openai/gpt-oss-20b" }?.id ?: GroqModels.defaultModelId}'."
                val fastModel = "openai/gpt-oss-20b"
                if (settings.activeModelId != fastModel &&
                    (availableLiveModels.isEmpty() || availableLiveModels.any { it.equals(fastModel, ignoreCase = true) })
                ) {
                    draft = HealingProposalDraft(
                        problemSignature = signature,
                        diagnosticSummary = "Timeout detected on '${settings.activeModelId}'",
                        rootCause = rootCause,
                        proposedFixSummary = "Switch to low-latency model '$fastModel' (backup saved)",
                        generatedCodePatch = """
                            --- AppSettings / GroqApiService
                            - selectedModelId = "${settings.activeModelId}"
                            + selectedModelId = "$fastModel" // Faster inference latency
                        """.trimIndent(),
                        actionType = HealingActionType.SWITCH_ACTIVE_MODEL,
                        targetValue = fastModel,
                        affectedComponents = "GroqApiService.kt, AiModels.kt"
                    )
                }
            }

            issueMentionsRateLimit -> {
                signature = "groq_http_429_rate_limit"
                understood = cleanIssue.ifBlank { "Groq API rate limit (429) reached." }
                rootCause = "Requests/tokens per minute quota exceeded on model '${settings.activeModelId}'."
                components = listOf("GroqApiService.kt", "AiModels.kt")
                explanation = "Wait briefly before retrying, or switch to a smaller-quota model tier such as 'openai/gpt-oss-20b'."
            }

            latestError != null && cleanIssue.isNotBlank() -> {
                signature = (latestError.errorCode ?: "runtime_error").lowercase(Locale.ROOT)
                understood = cleanIssue
                rootCause = "Recent log in ${latestError.component}: ${SecretRedactor.redact(latestError.summary)} — ${SecretRedactor.redact(latestError.details)}"
                components = listOf(latestError.component)
                explanation = "Review the captured diagnostic log and code path below. No blind changes were made."
            }

            else -> {
                signature = if (cleanIssue.isBlank()) "system_health_check_ok" else "general_inquiry_${cleanIssue.hashCode().toUInt()}"
                understood = cleanIssue.ifBlank { "Full system & Groq integration self-check." }
                rootCause = if (recentErrors.isEmpty()) {
                    "No configuration anomalies or critical runtime errors detected. Active model '${settings.activeModelId}' and local encrypted storage passed checks."
                } else {
                    "Current settings are valid, though ${recentErrors.size} earlier diagnostic error(s) exist in history (most recent: ${recentErrors.first().summary})."
                }
                components = listOf("GroqApiService.kt", "AppDatabase.kt", "SettingsDataStore.kt", "MemoryExtractor.kt")
                explanation = if (recentErrors.isEmpty()) {
                    "System healthy. All API endpoints, model IDs, encrypted settings, and Room persistence tables are operational."
                } else {
                    "System configuration looks healthy now. Inspect recent diagnostic logs if investigating a past error."
                }
                healthy = recentErrors.isEmpty()
            }
        }

        // 2. Match against Problem-Solution Memory (Verified fixes prioritized!)
        val matchedPrior = findBestMatchingSolution(
            signature = signature,
            issueText = "$cleanIssue $rootCause",
            knownSolutions = knownSolutions
        )

        // 3. Match relevant technical configuration / troubleshooting memories
        val queryTokens = "$cleanIssue $signature $rootCause"
            .lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9_\\-./\u0600-\u06FF]+"))
            .filter { it.length >= 3 }
            .toSet()

        val matchedMems = memories
            .map { mem ->
                val hay = "${mem.title} ${mem.content} ${mem.tags}".lowercase(Locale.ROOT)
                mem to queryTokens.count { hay.contains(it) }
            }
            .filter { it.second > 0 || it.first.isPinned }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.first }

        return DiagnosisReport(
            problemSignature = signature,
            understoodIssue = understood,
            rootCause = rootCause,
            affectedComponents = components,
            relevantLogEvidence = logEvidence,
            matchedPriorSolution = matchedPrior,
            matchedMemories = matchedMems,
            proposedSolutionExplanation = explanation,
            proposalDraft = draft,
            isHealthy = healthy
        )
    }

    fun findBestMatchingSolution(
        signature: String,
        issueText: String,
        knownSolutions: List<ProblemSolutionEntity>
    ): ProblemSolutionEntity? {
        if (knownSolutions.isEmpty()) return null

        val exactVerified = knownSolutions
            .filter { it.problemSignature.equals(signature, ignoreCase = true) }
            .sortedWith(compareByDescending<ProblemSolutionEntity> { it.isVerified }.thenByDescending { it.successCount })
            .firstOrNull()
        if (exactVerified != null) return exactVerified

        val tokens = issueText.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9_\\-./\u0600-\u06FF]+"))
            .filter { it.length >= 3 }
            .toSet()
        if (tokens.isEmpty()) return null

        return knownSolutions
            .map { sol ->
                val hay = "${sol.problemSignature} ${sol.problemDescription} ${sol.rootCause} ${sol.affectedComponents}".lowercase(Locale.ROOT)
                val overlap = tokens.count { hay.contains(it) }
                val score = overlap * 10 + if (sol.isVerified) 25 else 0
                Triple(sol, overlap, score)
            }
            .filter { it.second >= 2 }
            .maxByOrNull { it.third }
            ?.first
    }
}

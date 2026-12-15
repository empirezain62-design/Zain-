package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.healing.DiagnosisReport
import com.example.data.healing.HealingExecutionResult
import com.example.data.healing.MemoryContextBuilder
import com.example.data.healing.MemoryExtractor
import com.example.data.healing.SelfDiagnosisEngine
import com.example.data.healing.SelfHealingEngine
import com.example.data.local.AuditLogEntity
import com.example.data.local.ConfigSnapshotEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.HealingProposalEntity
import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ProblemSolutionEntity
import com.example.data.local.SecretRedactor
import com.example.data.local.SettingsDataStore
import com.example.data.model.AppSettings
import com.example.data.remote.GroqApiService
import com.example.data.remote.GroqResult
import kotlinx.coroutines.flow.Flow

class MemoryHealingRepository(
    private val context: Context,
    private val memoryDao: MemoryDao,
    private val settingsDataStore: SettingsDataStore,
    private val groqApiService: GroqApiService,
    private val networkChecker: () -> Boolean = { isNetworkConnected(context) }
) {
    private val healingEngine = SelfHealingEngine(memoryDao, settingsDataStore, groqApiService)

    val memories: Flow<List<MemoryEntryEntity>> = memoryDao.observeAllMemories()
    val problemSolutions: Flow<List<ProblemSolutionEntity>> = memoryDao.observeProblemSolutions()
    val diagnosticLogs: Flow<List<DiagnosticLogEntity>> = memoryDao.observeDiagnosticLogs()
    val healingProposals: Flow<List<HealingProposalEntity>> = memoryDao.observeHealingProposals()
    val configSnapshots: Flow<List<ConfigSnapshotEntity>> = memoryDao.observeConfigSnapshots()
    val auditLogs: Flow<List<AuditLogEntity>> = memoryDao.observeAuditLogs()

    suspend fun buildSystemMemoryContext(currentPrompt: String): String? {
        val allMemories = memoryDao.getAllMemoriesSnapshot()
        val allSolutions = memoryDao.getProblemSolutionsSnapshot()
        return MemoryContextBuilder.buildSystemMemoryContext(
            memories = allMemories,
            solutions = allSolutions,
            currentPrompt = currentPrompt
        )
    }

    suspend fun processInteractionMemory(
        userPrompt: String,
        assistantReply: String,
        modelId: String?
    ): Int {
        val candidates = MemoryExtractor.extractFromTurn(userPrompt, assistantReply, modelId)
        if (candidates.isEmpty()) return 0
        var savedCount = 0
        val now = System.currentTimeMillis()
        for (c in candidates) {
            val existing = memoryDao.findMemoryByTitleAndCategory(c.title, c.category)
            if (existing != null) {
                memoryDao.updateMemory(
                    existing.copy(
                        content = SecretRedactor.redact(c.content),
                        tags = c.tags,
                        sourceModelId = modelId,
                        confidence = maxOf(existing.confidence, c.confidence),
                        updatedAt = now
                    )
                )
            } else {
                memoryDao.insertMemory(
                    MemoryEntryEntity(
                        category = c.category,
                        title = SecretRedactor.redact(c.title),
                        content = SecretRedactor.redact(c.content),
                        tags = c.tags,
                        sourceModelId = modelId,
                        confidence = c.confidence,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            savedCount++
        }
        if (savedCount > 0) {
            memoryDao.insertAuditLog(
                AuditLogEntity(
                    actor = "SYSTEM",
                    action = "MEMORY_EXTRACTED",
                    detail = "Extracted $savedCount durable memory item(s) using model ${modelId ?: "unknown"}",
                    success = true
                )
            )
        }
        return savedCount
    }

    suspend fun logEvent(
        severity: String,
        component: String,
        errorCode: String?,
        modelId: String?,
        summary: String,
        details: String
    ) {
        memoryDao.insertDiagnosticLog(
            DiagnosticLogEntity(
                severity = severity,
                component = component,
                errorCode = errorCode,
                modelId = modelId,
                summary = SecretRedactor.redact(summary),
                details = SecretRedactor.redact(details)
            )
        )
        memoryDao.pruneOldDiagnosticLogs()
    }

    suspend fun recordApiOutcomeAndDiagnoseIfNeeded(
        settings: AppSettings,
        prompt: String,
        imageDataUri: String?,
        result: GroqResult
    ): DiagnosisReport? {
        return when (result) {
            is GroqResult.Success -> {
                logEvent(
                    severity = "INFO",
                    component = "GroqApiService",
                    errorCode = null,
                    modelId = result.modelUsed,
                    summary = "Chat completion succeeded via ${result.modelUsed}",
                    details = "Prompt length=${prompt.length}, reply length=${result.reply.length}"
                )
                null
            }

            is GroqResult.VisionUnsupported -> {
                logEvent(
                    severity = "WARN",
                    component = "GroqApiService",
                    errorCode = "VISION_UNSUPPORTED",
                    modelId = result.modelId,
                    summary = "Vision unsupported on model '${result.modelId}'",
                    details = "Attached image payload rejected; multimodal model required."
                )
                runDiagnosisAndRegisterProposal(
                    reportedIssue = "Image upload failed on ${result.modelId}",
                    settings = settings,
                    pendingImageDataUri = imageDataUri,
                    cachedLiveModels = null
                )
            }

            is GroqResult.ModelUnavailable -> {
                logEvent(
                    severity = "ERROR",
                    component = "GroqApiService",
                    errorCode = "HTTP_404",
                    modelId = result.requestedModelId,
                    summary = "Model '${result.requestedModelId}' unavailable on Groq",
                    details = result.message
                )
                val cachedList = result.replacementModelId?.let { listOf(it) }
                runDiagnosisAndRegisterProposal(
                    reportedIssue = result.message,
                    settings = settings,
                    pendingImageDataUri = imageDataUri,
                    cachedLiveModels = cachedList?.let { Result.success(it) }
                )
            }

            is GroqResult.Error -> {
                val code = when {
                    result.isAuthError || result.message.contains("401") -> "HTTP_401"
                    result.message.contains("400") -> "HTTP_400"
                    result.message.contains("429") -> "HTTP_429"
                    result.message.contains("500") || result.message.contains("Server Error") -> "HTTP_500"
                    result.message.contains("timeout", ignoreCase = true) -> "TIMEOUT"
                    else -> "API_ERROR"
                }
                logEvent(
                    severity = "ERROR",
                    component = "GroqApiService",
                    errorCode = code,
                    modelId = settings.activeModelId,
                    summary = result.message.take(140),
                    details = result.message
                )
                runDiagnosisAndRegisterProposal(
                    reportedIssue = result.message,
                    settings = settings,
                    pendingImageDataUri = imageDataUri,
                    cachedLiveModels = null
                )
            }
        }
    }

    suspend fun runDiagnosisAndRegisterProposal(
        reportedIssue: String,
        settings: AppSettings,
        pendingImageDataUri: String? = null,
        cachedLiveModels: Result<List<String>>? = null
    ): DiagnosisReport {
        val recentLogs = memoryDao.getRecentDiagnosticLogs(40)
        val solutions = memoryDao.getProblemSolutionsSnapshot()
        val allMemories = memoryDao.getAllMemoriesSnapshot()

        val liveModelsResult = cachedLiveModels ?: if (settings.isConfigured) {
            groqApiService.fetchAvailableModels(settings, forceRefresh = false)
        } else {
            null
        }

        val report = SelfDiagnosisEngine.diagnose(
            reportedIssue = reportedIssue,
            settings = settings,
            pendingImageDataUri = pendingImageDataUri,
            recentLogs = recentLogs,
            knownSolutions = solutions,
            memories = allMemories,
            liveModelsResult = liveModelsResult,
            networkConnected = networkChecker()
        )

        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "SYSTEM",
                action = "DIAGNOSIS_RUN",
                detail = "Signature=${report.problemSignature}, healthy=${report.isHealthy}, matchedPrior=${report.matchedPriorSolution != null}",
                success = true
            )
        )

        val draft = report.proposalDraft
        if (draft != null) {
            healingEngine.registerValidatedProposal(
                draft = draft,
                currentSettings = settings,
                liveModels = liveModelsResult?.getOrNull().orEmpty()
            )
        }

        return report
    }

    suspend fun approveAndApplyProposal(
        proposalId: Long,
        verifyLiveEndpoint: Boolean = true
    ): HealingExecutionResult {
        return healingEngine.approveAndApplyProposal(proposalId, verifyLiveEndpoint)
    }

    suspend fun rejectProposal(proposalId: Long): Boolean {
        return healingEngine.rejectProposal(proposalId)
    }

    suspend fun createManualBackup(settings: AppSettings, reason: String): Long {
        return healingEngine.createSnapshot(settings, reason)
    }

    suspend fun rollbackToSnapshot(snapshotId: Long): HealingExecutionResult {
        return healingEngine.rollbackToSnapshot(snapshotId)
    }

    // --- User Memory & Solution Controls ---
    suspend fun saveOrUpdateMemory(
        id: Long?,
        category: String,
        title: String,
        content: String,
        tags: String,
        isPinned: Boolean
    ) {
        val cleanTitle = SecretRedactor.redact(title.trim())
        val cleanContent = SecretRedactor.redact(content.trim())
        if (cleanTitle.isEmpty() || cleanContent.isEmpty()) return
        val now = System.currentTimeMillis()
        if (id != null && id > 0L) {
            val existing = memoryDao.getAllMemoriesSnapshot().firstOrNull { it.id == id }
            if (existing != null) {
                memoryDao.updateMemory(
                    existing.copy(
                        category = category,
                        title = cleanTitle,
                        content = cleanContent,
                        tags = SecretRedactor.redact(tags.trim()),
                        confidence = 1.0f,
                        isPinned = isPinned,
                        updatedAt = now
                    )
                )
                memoryDao.insertAuditLog(
                    AuditLogEntity(
                        actor = "USER",
                        action = "MEMORY_EDITED",
                        detail = "Edited memory #$id ($cleanTitle)",
                        success = true
                    )
                )
                return
            }
        }
        val newId = memoryDao.insertMemory(
            MemoryEntryEntity(
                category = category,
                title = cleanTitle,
                content = cleanContent,
                tags = SecretRedactor.redact(tags.trim()),
                confidence = 1.0f,
                isPinned = isPinned,
                createdAt = now,
                updatedAt = now
            )
        )
        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "USER",
                action = "MEMORY_CREATED",
                detail = "Added memory #$newId ($cleanTitle)",
                success = true
            )
        )
    }

    suspend fun deleteMemory(id: Long) {
        memoryDao.deleteMemoryById(id)
        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "USER",
                action = "MEMORY_DELETED",
                detail = "Deleted memory #$id",
                success = true
            )
        )
    }

    suspend fun updateProblemSolution(solution: ProblemSolutionEntity) {
        memoryDao.updateProblemSolution(
            solution.copy(
                problemDescription = SecretRedactor.redact(solution.problemDescription),
                rootCause = SecretRedactor.redact(solution.rootCause),
                proposedSolution = SecretRedactor.redact(solution.proposedSolution),
                correctSolution = SecretRedactor.redact(solution.correctSolution),
                testResults = SecretRedactor.redact(solution.testResults),
                updatedAt = System.currentTimeMillis()
            )
        )
        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "USER",
                action = "SOLUTION_EDITED",
                detail = "Edited solution #${solution.id} (${solution.problemSignature})",
                success = true
            )
        )
    }

    suspend fun verifyProblemSolution(solution: ProblemSolutionEntity, settings: AppSettings): Boolean {
        val liveCheck = if (settings.isConfigured) {
            groqApiService.fetchAvailableModels(settings, forceRefresh = true)
        } else {
            null
        }
        val passed = when {
            liveCheck != null && liveCheck.isSuccess -> {
                val active = settings.activeModelId
                val live = liveCheck.getOrNull().orEmpty()
                live.isEmpty() || live.any { it.equals(active, ignoreCase = true) }
            }
            liveCheck != null && liveCheck.isFailure -> false
            else -> settings.activeModelId.isNotBlank()
        }
        val testResultText = if (passed) {
            "Verified on ${settings.activeModelId} at ${System.currentTimeMillis()}"
        } else {
            SecretRedactor.redact("Verification failed: ${liveCheck?.exceptionOrNull()?.message ?: "Configuration check failed"}")
        }
        memoryDao.updateProblemSolution(
            solution.copy(
                isVerified = passed,
                testResults = testResultText,
                updatedAt = System.currentTimeMillis()
            )
        )
        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "USER",
                action = "SOLUTION_VERIFICATION",
                detail = "Solution #${solution.id} (${solution.problemSignature}) verified=$passed",
                success = passed
            )
        )
        return passed
    }

    suspend fun deleteProblemSolution(id: Long) {
        memoryDao.deleteProblemSolutionById(id)
        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "USER",
                action = "SOLUTION_DELETED",
                detail = "Deleted solution #$id",
                success = true
            )
        )
    }

    suspend fun clearDiagnosticLogs() {
        memoryDao.clearDiagnosticLogs()
        memoryDao.insertAuditLog(
            AuditLogEntity(
                actor = "USER",
                action = "DIAGNOSTIC_LOGS_CLEARED",
                detail = "User cleared redacted diagnostic logs",
                success = true
            )
        )
    }

    companion object {
        fun isNetworkConnected(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }
}

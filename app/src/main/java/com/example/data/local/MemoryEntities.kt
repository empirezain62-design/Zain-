package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object MemoryCategory {
    const val USER_PREFERENCE = "USER_PREFERENCE"
    const val PROJECT_DETAIL = "PROJECT_DETAIL"
    const val TECHNICAL_CONFIG = "TECHNICAL_CONFIG"
    const val TROUBLESHOOTING_PROCEDURE = "TROUBLESHOOTING_PROCEDURE"

    val all = listOf(
        USER_PREFERENCE,
        PROJECT_DETAIL,
        TECHNICAL_CONFIG,
        TROUBLESHOOTING_PROCEDURE
    )

    fun label(category: String): String = when (category) {
        USER_PREFERENCE -> "Preference"
        PROJECT_DETAIL -> "Project Detail"
        TECHNICAL_CONFIG -> "Tech Config"
        TROUBLESHOOTING_PROCEDURE -> "Procedure"
        else -> category
    }
}

object ValidationStatus {
    const val PENDING_VALIDATION = "PENDING_VALIDATION"
    const val VALIDATED_SAFE = "VALIDATED_SAFE"
    const val VALIDATION_FAILED = "VALIDATION_FAILED"
}

object ApprovalStatus {
    const val AWAITING_AUTHORIZATION = "AWAITING_AUTHORIZATION"
    const val APPLIED = "APPLIED"
    const val REJECTED = "REJECTED"
    const val ROLLED_BACK = "ROLLED_BACK"
}

object HealingActionType {
    const val SWITCH_ACTIVE_MODEL = "SWITCH_ACTIVE_MODEL"
    const val SWITCH_VISION_MODEL = "SWITCH_VISION_MODEL"
    const val NORMALIZE_MODEL_ID = "NORMALIZE_MODEL_ID"
    const val DISABLE_BROKEN_CUSTOM_MODEL = "DISABLE_BROKEN_CUSTOM_MODEL"
    const val ENABLE_CHAT_HISTORY = "ENABLE_CHAT_HISTORY"
    const val CODE_PATCH_REVIEW = "CODE_PATCH_REVIEW"
}

/**
 * Redacts Groq API keys, Bearer tokens, and authorization credentials before any diagnostic,
 * memory, backup, or audit entry is persisted to disk.
 */
object SecretRedactor {
    private val groqKeyRegex = Regex("""gsk_[A-Za-z0-9_\-]{8,}""")
    private val tavilyKeyRegex = Regex("""tvly-[A-Za-z0-9_\-]{8,}""")
    private val geminiKeyRegex = Regex("""AIza[0-9A-Za-z_\-]{16,}""")
    private val bearerRegex = Regex("""(?i)(Bearer\s+)[A-Za-z0-9._\-]{8,}""")
    private val authHeaderRegex = Regex("""(?i)(api[_\-\s]?key|x-goog-api-key|authorization|token|secret)\s*[:=]\s*["']?[A-Za-z0-9._\-]{8,}["']?""")

    fun redact(input: String): String {
        if (input.isEmpty()) return input
        var sanitized = groqKeyRegex.replace(input, "gsk_[REDACTED]")
        sanitized = tavilyKeyRegex.replace(sanitized, "tvly-[REDACTED]")
        sanitized = geminiKeyRegex.replace(sanitized, "AIza[REDACTED]")
        sanitized = bearerRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        sanitized = authHeaderRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}=[REDACTED]"
        }
        return sanitized
    }

    fun containsSecret(input: String): Boolean {
        return groqKeyRegex.containsMatchIn(input) ||
            tavilyKeyRegex.containsMatchIn(input) ||
            geminiKeyRegex.containsMatchIn(input) ||
            bearerRegex.containsMatchIn(input)
    }
}

@Entity(
    tableName = "permanent_memories",
    indices = [Index(value = ["category"]), Index(value = ["updatedAt"])]
)
data class MemoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String,
    val title: String,
    val content: String,
    val tags: String = "",
    val sourceModelId: String? = null,
    val confidence: Float = 1.0f,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "problem_solutions",
    indices = [Index(value = ["problemSignature"]), Index(value = ["isVerified"])]
)
data class ProblemSolutionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val problemSignature: String,
    val problemDescription: String,
    val rootCause: String,
    val proposedSolution: String,
    val correctSolution: String,
    val affectedComponents: String,
    val testResults: String,
    val isVerified: Boolean = false,
    val successCount: Int = 0,
    val resolvedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "diagnostic_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["severity"])]
)
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val severity: String, // INFO, WARN, ERROR, CRITICAL
    val component: String,
    val errorCode: String? = null,
    val modelId: String? = null,
    val summary: String,
    val details: String
)

@Entity(
    tableName = "config_snapshots",
    indices = [Index(value = ["createdAt"])]
)
data class ConfigSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val reason: String,
    val selectedModelId: String,
    val customModelId: String,
    val useCustomModel: Boolean,
    val backendProxyUrl: String,
    val languageId: String,
    val themePresetId: String,
    val glassmorphismEnabled: Boolean,
    val autoSpeakResponses: Boolean,
    val voiceRate: Float,
    val voicePitch: Float,
    val saveChatHistory: Boolean,
    val isRestored: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "healing_proposals",
    indices = [Index(value = ["approvalStatus"]), Index(value = ["createdAt"])]
)
data class HealingProposalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val problemSignature: String,
    val diagnosticSummary: String,
    val rootCause: String,
    val proposedFixSummary: String,
    val generatedCodePatch: String,
    val actionType: String,
    val targetValue: String,
    val affectedComponents: String,
    val validationStatus: String,
    val validationReport: String,
    val approvalStatus: String = ApprovalStatus.AWAITING_AUTHORIZATION,
    val snapshotId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["timestamp"])]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val actor: String, // SYSTEM or USER
    val action: String,
    val detail: String,
    val success: Boolean = true
)

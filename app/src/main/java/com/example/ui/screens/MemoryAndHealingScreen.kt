package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.healing.DiagnosisReport
import com.example.data.local.ApprovalStatus
import com.example.data.local.AuditLogEntity
import com.example.data.local.ConfigSnapshotEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.HealingProposalEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ProblemSolutionEntity
import com.example.data.local.ValidationStatus
import com.example.ui.components.NexusReactiveBackdrop
import com.example.ui.components.hudCornerAccents
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalZsNexusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryAndHealingScreen(
    memories: List<MemoryEntryEntity>,
    problemSolutions: List<ProblemSolutionEntity>,
    diagnosticLogs: List<DiagnosticLogEntity>,
    healingProposals: List<HealingProposalEntity>,
    configSnapshots: List<ConfigSnapshotEntity>,
    auditLogs: List<AuditLogEntity>,
    latestDiagnosisReport: DiagnosisReport?,
    isRunningDiagnosis: Boolean,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onRunDiagnosis: (String) -> Unit,
    onApproveProposal: (Long) -> Unit,
    onRejectProposal: (Long) -> Unit,
    onCreateBackup: (String) -> Unit,
    onRollbackSnapshot: (Long) -> Unit,
    onSaveOrUpdateMemory: (Long?, String, String, String, String, Boolean) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onUpdateSolution: (ProblemSolutionEntity) -> Unit,
    onVerifySolution: (ProblemSolutionEntity) -> Unit,
    onDeleteSolution: (Long) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val colors = LocalZsNexusColors.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var issueQuery by remember { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<MemoryEntryEntity?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var editingSolution by remember { mutableStateOf<ProblemSolutionEntity?>(null) }

    val tabs = listOf(
        "Self-Heal" to healingProposals.count { it.approvalStatus == ApprovalStatus.AWAITING_AUTHORIZATION },
        "Memory" to memories.size,
        "Solutions" to problemSolutions.size,
        "Audit & Logs" to diagnosticLogs.size
    )

    Box(modifier = modifier.fillMaxSize()) {
        NexusReactiveBackdrop(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardElevated.copy(alpha = 0.72f))
                        .border(1.dp, colors.goldBorder, RoundedCornerShape(14.dp))
                        .testTag("memory_healing_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate back",
                        tint = colors.goldLight
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Memory & Self-Healing",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.goldLight
                    )
                    Text(
                        text = "Diagnostics, Verified Fixes & Rollback Vault",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.cyberCyan.copy(alpha = 0.55f),
                                colors.goldLight.copy(alpha = 0.75f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Spacer(modifier = Modifier.height(6.dp))

        // Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { index, (label, badgeCount) ->
                val active = selectedTab == index
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) colors.goldPrimary else colors.glassSurface)
                        .border(
                            1.dp,
                            if (active) colors.goldLight else colors.goldBorder,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { selectedTab = index }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("vault_tab_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (badgeCount > 0) "$label ($badgeCount)" else label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) Color(0xFF080807) else colors.textPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Tab Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            VaultCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, tint = colors.goldPrimary)
                                    Text("Self-Diagnosis Engine", style = MaterialTheme.typography.titleMedium, color = colors.goldLight)
                                }
                                OutlinedTextField(
                                    value = issueQuery,
                                    onValueChange = { issueQuery = it },
                                    label = { Text("Describe issue (optional)") },
                                    placeholder = { Text("e.g., Llama 3.3 70B returns 404 or image fails") },
                                    colors = vaultFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("diagnosis_issue_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onRunDiagnosis(issueQuery) },
                                        enabled = !isRunningDiagnosis,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.goldPrimary,
                                            contentColor = Color(0xFF080807)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("run_self_diagnosis_button")
                                    ) {
                                        if (isRunningDiagnosis) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF080807), strokeWidth = 2.dp)
                                        } else {
                                            Text("Run Self-Diagnosis")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onCreateBackup("Manual safety checkpoint") },
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldBorder),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("create_manual_backup_button")
                                    ) {
                                        Text("Save Backup", color = colors.goldLight)
                                    }
                                }
                            }
                        }

                        if (latestDiagnosisReport != null) {
                            item {
                                DiagnosisReportCard(report = latestDiagnosisReport)
                            }
                        }

                        item {
                            Text(
                                text = "PROPOSED FIXES (USER AUTHORIZATION REQUIRED)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.goldPrimary
                            )
                        }

                        if (healingProposals.isEmpty()) {
                            item {
                                EmptyVaultHint("No pending or historical healing proposals yet.")
                            }
                        } else {
                            items(healingProposals, key = { "prop_${it.id}" }) { prop ->
                                ProposalCard(
                                    proposal = prop,
                                    onApprove = { onApproveProposal(prop.id) },
                                    onReject = { onRejectProposal(prop.id) }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "BACKUPS & ROLLBACK SNAPSHOTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.goldPrimary
                            )
                        }

                        if (configSnapshots.isEmpty()) {
                            item {
                                EmptyVaultHint("Snapshots are automatically saved before any authorized fix or via 'Save Backup'.")
                            }
                        } else {
                            items(configSnapshots, key = { "snap_${it.id}" }) { snap ->
                                SnapshotCard(
                                    snapshot = snap,
                                    onRollback = { onRollbackSnapshot(snap.id) }
                                )
                            }
                        }
                    }

                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PERMANENT MEMORIES (ALL MODELS)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.goldPrimary
                                )
                                Button(
                                    onClick = { showAddMemoryDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.goldPrimary,
                                        contentColor = Color(0xFF080807)
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("add_memory_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Memory")
                                }
                            }
                        }

                        if (memories.isEmpty()) {
                            item {
                                EmptyVaultHint("Durable preferences, project details, technical configurations, and troubleshooting facts appear here automatically or when added manually.")
                            }
                        } else {
                            items(memories, key = { "mem_${it.id}" }) { memory ->
                                MemoryItemCard(
                                    memory = memory,
                                    onTogglePin = {
                                        onSaveOrUpdateMemory(
                                            memory.id,
                                            memory.category,
                                            memory.title,
                                            memory.content,
                                            memory.tags,
                                            !memory.isPinned
                                        )
                                    },
                                    onEdit = { editingMemory = memory },
                                    onDelete = { onDeleteMemory(memory.id) }
                                )
                            }
                        }
                    }

                    2 -> {
                        item {
                            Text(
                                text = "PROBLEM-SOLUTION MEMORY",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.goldPrimary
                            )
                        }
                        if (problemSolutions.isEmpty()) {
                            item {
                                EmptyVaultHint("Verified troubleshooting fixes and resolution dates are saved automatically whenever a fix passes validation.")
                            }
                        } else {
                            items(problemSolutions, key = { "sol_${it.id}" }) { sol ->
                                SolutionItemCard(
                                    solution = sol,
                                    onVerify = { onVerifySolution(sol) },
                                    onEdit = { editingSolution = sol },
                                    onDelete = { onDeleteSolution(sol.id) }
                                )
                            }
                        }
                    }

                    3 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "REDACTED DIAGNOSTIC LOGS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.goldPrimary
                                )
                                if (diagnosticLogs.isNotEmpty()) {
                                    TextButton(onClick = onClearLogs, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("Clear Logs", color = CrimsonError)
                                    }
                                }
                            }
                        }

                        if (diagnosticLogs.isEmpty()) {
                            item { EmptyVaultHint("No diagnostic logs recorded yet.") }
                        } else {
                            items(diagnosticLogs.take(40), key = { "log_${it.id}" }) { log ->
                                VaultCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${log.severity} • ${log.component}${log.errorCode?.let { " ($it)" } ?: ""}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when (log.severity) {
                                                "ERROR", "CRITICAL" -> CrimsonError
                                                "WARN" -> AmberWarning
                                                else -> EmeraldSuccess
                                            }
                                        )
                                        Text(formatDate(log.timestamp), style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                    }
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                                    if (log.details.isNotBlank()) {
                                        Text(log.details, style = MaterialTheme.typography.labelSmall, color = colors.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.Shield, contentDescription = null, tint = colors.goldPrimary, modifier = Modifier.size(16.dp))
                                Text("SECURITY AUDIT LOG", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary)
                            }
                        }

                        if (auditLogs.isEmpty()) {
                            item { EmptyVaultHint("Audit trail will log diagnoses, backups, authorizations, edits, deletions, and rollbacks.") }
                        } else {
                            items(auditLogs.take(50), key = { "audit_${it.id}" }) { entry ->
                                VaultCard {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            text = "[${entry.actor}] ${entry.action}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (entry.success) colors.goldLight else CrimsonError
                                        )
                                        Text(formatDate(entry.timestamp), style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                    }
                                    Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
        }
    }

    if (showAddMemoryDialog || editingMemory != null) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = {
                showAddMemoryDialog = false
                editingMemory = null
            },
            onSave = { category, title, content, tags, pinned ->
                onSaveOrUpdateMemory(editingMemory?.id, category, title, content, tags, pinned)
                showAddMemoryDialog = false
                editingMemory = null
            }
        )
    }

    val solTarget = editingSolution
    if (solTarget != null) {
        SolutionEditorDialog(
            solution = solTarget,
            onDismiss = { editingSolution = null },
            onSave = { updated ->
                onUpdateSolution(updated)
                editingSolution = null
            }
        )
    }
}

@Composable
private fun DiagnosisReportCard(report: DiagnosisReport) {
    val colors = LocalZsNexusColors.current
    val statusColor = if (report.isHealthy) EmeraldSuccess else AmberWarning
    VaultCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (report.isHealthy) "Diagnosis: Healthy" else "Diagnosis: Issue Identified",
                style = MaterialTheme.typography.titleMedium,
                color = statusColor
            )
            Text(formatDate(report.timestamp), style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        }
        Text("Issue: ${report.understoodIssue}", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
        Text("Root Cause: ${report.rootCause}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        Text("Components: ${report.affectedComponents.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary)
        Text("Safest Plan: ${report.proposedSolutionExplanation}", style = MaterialTheme.typography.bodySmall, color = colors.goldLight)
        report.matchedPriorSolution?.let { prior ->
            val tag = if (prior.isVerified) "PRIOR VERIFIED FIX" else "UNVERIFIED SUGGESTION"
            Text(
                text = "$tag (reused ${prior.successCount}x): ${prior.correctSolution}",
                style = MaterialTheme.typography.labelSmall,
                color = if (prior.isVerified) EmeraldSuccess else AmberWarning
            )
        }
    }
}

@Composable
private fun ProposalCard(
    proposal: HealingProposalEntity,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val colors = LocalZsNexusColors.current
    val isPending = proposal.approvalStatus == ApprovalStatus.AWAITING_AUTHORIZATION
    val isValidated = proposal.validationStatus == ValidationStatus.VALIDATED_SAFE

    VaultCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StatusChip(
                text = proposal.validationStatus,
                color = if (isValidated) EmeraldSuccess else CrimsonError
            )
            StatusChip(
                text = proposal.approvalStatus,
                color = when (proposal.approvalStatus) {
                    ApprovalStatus.APPLIED -> EmeraldSuccess
                    ApprovalStatus.REJECTED, ApprovalStatus.ROLLED_BACK -> CrimsonError
                    else -> colors.goldLight
                }
            )
        }
        Text(proposal.proposedFixSummary, style = MaterialTheme.typography.titleMedium, color = colors.goldLight)
        Text("Root cause: ${proposal.rootCause}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        Text("Files/Modules: ${proposal.affectedComponents}", style = MaterialTheme.typography.labelSmall, color = colors.goldPrimary)
        if (proposal.generatedCodePatch.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.background)
                    .border(1.dp, colors.goldBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = proposal.generatedCodePatch,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = colors.textPrimary
                )
            }
        }
        Text("Validation: ${proposal.validationReport}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        if (isPending) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApprove,
                    enabled = isValidated,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.goldPrimary,
                        contentColor = Color(0xFF080807)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("approve_proposal_${proposal.id}")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve & Apply")
                }
                OutlinedButton(
                    onClick = onReject,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reject_proposal_${proposal.id}")
                ) {
                    Text("Reject", color = CrimsonError)
                }
            }
        }
    }
}

@Composable
private fun SnapshotCard(
    snapshot: ConfigSnapshotEntity,
    onRollback: () -> Unit
) {
    val colors = LocalZsNexusColors.current
    VaultCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(snapshot.reason, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Text(
                    text = "Model: ${snapshot.selectedModelId} • ${formatDate(snapshot.createdAt)}${if (snapshot.isRestored) " • Restored" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
            OutlinedButton(
                onClick = onRollback,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("rollback_snapshot_${snapshot.id}")
            ) {
                Icon(Icons.Outlined.Restore, contentDescription = null, tint = colors.goldLight, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Rollback", color = colors.goldLight)
            }
        }
    }
}

@Composable
private fun MemoryItemCard(
    memory: MemoryEntryEntity,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalZsNexusColors.current
    VaultCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusChip(MemoryCategory.label(memory.category), colors.goldLight)
            Row {
                IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = if (memory.isPinned) "Unpin memory" else "Pin memory",
                        tint = if (memory.isPinned) colors.goldPrimary else colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp).testTag("edit_memory_${memory.id}")) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit memory", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp).testTag("delete_memory_${memory.id}")) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete memory", tint = CrimsonError, modifier = Modifier.size(18.dp))
                }
            }
        }
        Text(memory.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text(memory.content, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        if (!memory.sourceModelId.isNullOrBlank()) {
            Text(
                text = "Captured via ${memory.sourceModelId} • Shared across all models",
                style = MaterialTheme.typography.labelSmall,
                color = colors.goldPrimary.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun SolutionItemCard(
    solution: ProblemSolutionEntity,
    onVerify: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalZsNexusColors.current
    VaultCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(
                text = if (solution.isVerified) "VERIFIED SOLUTION" else "UNVERIFIED SUGGESTION",
                color = if (solution.isVerified) EmeraldSuccess else AmberWarning
            )
            Row {
                IconButton(onClick = onVerify, modifier = Modifier.size(48.dp).testTag("verify_solution_${solution.id}")) {
                    Icon(Icons.Outlined.Verified, contentDescription = "Verify solution", tint = colors.goldLight, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit solution", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete solution", tint = CrimsonError, modifier = Modifier.size(18.dp))
                }
            }
        }
        Text(solution.problemDescription, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text("Root Cause: ${solution.rootCause}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        Text("Solution: ${solution.correctSolution}", style = MaterialTheme.typography.bodySmall, color = colors.goldLight)
        Text("Components: ${solution.affectedComponents}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        Text(
            text = "Tests: ${solution.testResults} • Reused ${solution.successCount}x • ${formatDate(solution.resolvedAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldSuccess.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryEntryEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit
) {
    val colors = LocalZsNexusColors.current
    var category by remember(initial) { mutableStateOf(initial?.category ?: MemoryCategory.USER_PREFERENCE) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
    var tags by remember(initial) { mutableStateOf(initial?.tags.orEmpty()) }
    var isPinned by remember(initial) { mutableStateOf(initial?.isPinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.goldLight,
        title = { Text(if (initial == null) "Save Permanent Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.all.forEach { cat ->
                        val active = category == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.goldPrimary else colors.background)
                                .border(1.dp, colors.goldBorder, RoundedCornerShape(8.dp))
                                .clickable { category = cat }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = MemoryCategory.label(cat),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color(0xFF080807) else colors.textPrimary
                            )
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, colors = vaultFieldColors(), singleLine = true)
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Details") }, colors = vaultFieldColors(), minLines = 2, maxLines = 4)
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma-separated)") }, colors = vaultFieldColors(), singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Pin across all models", color = colors.textPrimary, style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(category, title, content, tags, isPinned) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) {
                Text("Save", color = colors.goldLight)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textMuted) }
        }
    )
}

@Composable
private fun SolutionEditorDialog(
    solution: ProblemSolutionEntity,
    onDismiss: () -> Unit,
    onSave: (ProblemSolutionEntity) -> Unit
) {
    val colors = LocalZsNexusColors.current
    var desc by remember(solution) { mutableStateOf(solution.problemDescription) }
    var cause by remember(solution) { mutableStateOf(solution.rootCause) }
    var fix by remember(solution) { mutableStateOf(solution.correctSolution) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.goldLight,
        title = { Text("Edit Saved Solution") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Problem Description") }, colors = vaultFieldColors())
                OutlinedTextField(value = cause, onValueChange = { cause = it }, label = { Text("Root Cause") }, colors = vaultFieldColors())
                OutlinedTextField(value = fix, onValueChange = { fix = it }, label = { Text("Verified Solution") }, colors = vaultFieldColors())
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(solution.copy(problemDescription = desc, rootCause = cause, correctSolution = fix)) },
                enabled = desc.isNotBlank() && fix.isNotBlank()
            ) {
                Text("Update", color = colors.goldLight)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textMuted) }
        }
    )
}

@Composable
private fun VaultCard(content: @Composable () -> Unit) {
    val colors = LocalZsNexusColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.glassSurface, colors.card.copy(alpha = 0.94f))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.cyberCyan.copy(alpha = 0.35f),
                        colors.goldBorder
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .hudCornerAccents(
                primaryColor = colors.goldLight.copy(alpha = 0.65f),
                secondaryColor = colors.cyberCyan.copy(alpha = 0.65f),
                cornerLength = 8.dp
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun EmptyVaultHint(text: String) {
    val colors = LocalZsNexusColors.current
    VaultCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Memory, contentDescription = null, tint = colors.goldPrimary.copy(alpha = 0.7f))
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
    }
}

@Composable
private fun vaultFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalZsNexusColors.current.goldPrimary,
    unfocusedBorderColor = LocalZsNexusColors.current.goldBorder,
    focusedTextColor = LocalZsNexusColors.current.textPrimary,
    unfocusedTextColor = LocalZsNexusColors.current.textPrimary,
    focusedLabelColor = LocalZsNexusColors.current.goldLight,
    unfocusedLabelColor = LocalZsNexusColors.current.textMuted,
    cursorColor = LocalZsNexusColors.current.goldLight
)

private fun formatDate(timestamp: Long): String {
    return SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(timestamp))
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    // --- Permanent Memories ---
    @Query("SELECT * FROM permanent_memories ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntryEntity>>

    @Query("SELECT * FROM permanent_memories ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllMemoriesSnapshot(): List<MemoryEntryEntity>

    @Query("SELECT * FROM permanent_memories WHERE LOWER(title) = LOWER(:title) AND category = :category LIMIT 1")
    suspend fun findMemoryByTitleAndCategory(title: String, category: String): MemoryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(entry: MemoryEntryEntity): Long

    @Update
    suspend fun updateMemory(entry: MemoryEntryEntity)

    @Query("DELETE FROM permanent_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM permanent_memories")
    suspend fun clearAllMemories()

    // --- Problem-Solution Memory ---
    @Query("SELECT * FROM problem_solutions ORDER BY isVerified DESC, successCount DESC, updatedAt DESC")
    fun observeProblemSolutions(): Flow<List<ProblemSolutionEntity>>

    @Query("SELECT * FROM problem_solutions ORDER BY isVerified DESC, successCount DESC, updatedAt DESC")
    suspend fun getProblemSolutionsSnapshot(): List<ProblemSolutionEntity>

    @Query("SELECT * FROM problem_solutions WHERE problemSignature = :signature LIMIT 1")
    suspend fun findSolutionBySignature(signature: String): ProblemSolutionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProblemSolution(solution: ProblemSolutionEntity): Long

    @Update
    suspend fun updateProblemSolution(solution: ProblemSolutionEntity)

    @Query("DELETE FROM problem_solutions WHERE id = :id")
    suspend fun deleteProblemSolutionById(id: Long)

    // --- Diagnostic Logs ---
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC, id DESC LIMIT 200")
    fun observeDiagnosticLogs(): Flow<List<DiagnosticLogEntity>>

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentDiagnosticLogs(limit: Int = 50): List<DiagnosticLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosticLog(log: DiagnosticLogEntity): Long

    @Query("DELETE FROM diagnostic_logs WHERE id NOT IN (SELECT id FROM diagnostic_logs ORDER BY timestamp DESC, id DESC LIMIT 250)")
    suspend fun pruneOldDiagnosticLogs()

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearDiagnosticLogs()

    // --- Configuration Snapshots (Backups & Rollback) ---
    @Query("SELECT * FROM config_snapshots ORDER BY createdAt DESC, id DESC")
    fun observeConfigSnapshots(): Flow<List<ConfigSnapshotEntity>>

    @Query("SELECT * FROM config_snapshots WHERE id = :id LIMIT 1")
    suspend fun getSnapshotById(id: Long): ConfigSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ConfigSnapshotEntity): Long

    @Query("UPDATE config_snapshots SET isRestored = 1 WHERE id = :id")
    suspend fun markSnapshotRestored(id: Long)

    // --- Healing Proposals ---
    @Query("SELECT * FROM healing_proposals ORDER BY createdAt DESC, id DESC")
    fun observeHealingProposals(): Flow<List<HealingProposalEntity>>

    @Query("SELECT * FROM healing_proposals WHERE id = :id LIMIT 1")
    suspend fun getProposalById(id: Long): HealingProposalEntity?

    @Query("SELECT * FROM healing_proposals WHERE problemSignature = :signature AND approvalStatus = 'AWAITING_AUTHORIZATION' ORDER BY createdAt DESC LIMIT 1")
    suspend fun findPendingProposalBySignature(signature: String): HealingProposalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHealingProposal(proposal: HealingProposalEntity): Long

    @Update
    suspend fun updateHealingProposal(proposal: HealingProposalEntity)

    // --- Security & Action Audit Logs ---
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentAuditLogs(limit: Int = 100): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(auditLog: AuditLogEntity): Long
}

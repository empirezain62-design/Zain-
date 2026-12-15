package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntryEntity::class,
        ProblemSolutionEntity::class,
        DiagnosticLogEntity::class,
        ConfigSnapshotEntity::class,
        HealingProposalEntity::class,
        AuditLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `permanent_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `sourceModelId` TEXT,
                        `confidence` REAL NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_permanent_memories_category` ON `permanent_memories` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_permanent_memories_updatedAt` ON `permanent_memories` (`updatedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `problem_solutions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `problemSignature` TEXT NOT NULL,
                        `problemDescription` TEXT NOT NULL,
                        `rootCause` TEXT NOT NULL,
                        `proposedSolution` TEXT NOT NULL,
                        `correctSolution` TEXT NOT NULL,
                        `affectedComponents` TEXT NOT NULL,
                        `testResults` TEXT NOT NULL,
                        `isVerified` INTEGER NOT NULL,
                        `successCount` INTEGER NOT NULL,
                        `resolvedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_problem_solutions_problemSignature` ON `problem_solutions` (`problemSignature`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_problem_solutions_isVerified` ON `problem_solutions` (`isVerified`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `diagnostic_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `severity` TEXT NOT NULL,
                        `component` TEXT NOT NULL,
                        `errorCode` TEXT,
                        `modelId` TEXT,
                        `summary` TEXT NOT NULL,
                        `details` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnostic_logs_timestamp` ON `diagnostic_logs` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnostic_logs_severity` ON `diagnostic_logs` (`severity`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `config_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `selectedModelId` TEXT NOT NULL,
                        `customModelId` TEXT NOT NULL,
                        `useCustomModel` INTEGER NOT NULL,
                        `backendProxyUrl` TEXT NOT NULL,
                        `languageId` TEXT NOT NULL,
                        `themePresetId` TEXT NOT NULL,
                        `glassmorphismEnabled` INTEGER NOT NULL,
                        `autoSpeakResponses` INTEGER NOT NULL,
                        `voiceRate` REAL NOT NULL,
                        `voicePitch` REAL NOT NULL,
                        `saveChatHistory` INTEGER NOT NULL,
                        `isRestored` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_config_snapshots_createdAt` ON `config_snapshots` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `healing_proposals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `problemSignature` TEXT NOT NULL,
                        `diagnosticSummary` TEXT NOT NULL,
                        `rootCause` TEXT NOT NULL,
                        `proposedFixSummary` TEXT NOT NULL,
                        `generatedCodePatch` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `targetValue` TEXT NOT NULL,
                        `affectedComponents` TEXT NOT NULL,
                        `validationStatus` TEXT NOT NULL,
                        `validationReport` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `snapshotId` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `resolvedAt` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_healing_proposals_approvalStatus` ON `healing_proposals` (`approvalStatus`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_healing_proposals_createdAt` ON `healing_proposals` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `actor` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `success` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_timestamp` ON `audit_logs` (`timestamp`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `sourcesJson` TEXT DEFAULT NULL")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "zs_nexus_ai.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

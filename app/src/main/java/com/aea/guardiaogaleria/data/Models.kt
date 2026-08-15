package com.aea.guardiaogaleria.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SafetyLevel { PROTEGIDO, REVISAR, CANDIDATO }

enum class FileCategory {
    FOTO_PESSOAL, DOCUMENTO_PESSOAL, COMPROVANTE, GUIA, SCREENSHOT,
    DUPLICADO, FOTO_SEMELHANTE, FOTO_RUIM, VIDEO_GRANDE, VIDEO, DOCUMENTO,
    NAO_CLASSIFICADO
}

@Entity(tableName = "scanned_files", indices = [Index(value = ["sha256"]), Index(value = ["category"])])
data class ScannedFileEntity(
    @PrimaryKey val uri: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val modifiedAt: Long,
    val parentUri: String,
    val relativePath: String,
    val sha256: String,
    val perceptualHash: Long?,
    val category: FileCategory,
    val safetyLevel: SafetyLevel,
    val reason: String,
    val confidence: Float,
    val ocrText: String = "",
    val videoDurationMs: Long? = null,
    val videoWidth: Int? = null,
    val videoHeight: Int? = null,
    val selected: Boolean = false,
    val analyzedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quarantine_records", indices = [Index(value = ["currentUri"], unique = true)])
data class QuarantineRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalUri: String,
    val originalParentUri: String,
    val originalName: String,
    val originalRelativePath: String,
    val currentUri: String,
    val movedAt: Long,
    val size: Long,
    val sha256: String,
    val category: FileCategory,
    val reason: String,
    val confidence: Float,
    val recoveredAt: Long? = null,
    val recoveredUri: String? = null,
    val status: String = "NO_LIXO"
)

@Entity(tableName = "user_rules")
data class UserRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val pattern: String,
    val action: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class DashboardSummary(
    val totalFiles: Int = 0,
    val totalBytes: Long = 0,
    val duplicates: Int = 0,
    val screenshots: Int = 0,
    val documents: Int = 0,
    val receipts: Int = 0,
    val taxGuides: Int = 0,
    val personalPhotos: Int = 0,
    val protectedFiles: Int = 0,
    val similarPhotos: Int = 0,
    val badPhotos: Int = 0,
    val largeVideos: Int = 0,
    val unclassified: Int = 0,
    val candidateBytes: Long = 0
)

package com.aea.guardiaogaleria.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GuardiaoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<ScannedFileEntity>)

    @Query("DELETE FROM scanned_files")
    suspend fun clearScan()

    @Query("SELECT * FROM scanned_files ORDER BY safetyLevel DESC, size DESC")
    fun observeFiles(): Flow<List<ScannedFileEntity>>

    @Query("SELECT * FROM scanned_files WHERE selected = 1")
    suspend fun selectedFiles(): List<ScannedFileEntity>

    @Query("UPDATE scanned_files SET selected = :selected WHERE uri = :uri")
    suspend fun setSelected(uri: String, selected: Boolean)

    @Query("UPDATE scanned_files SET selected = :selected WHERE uri IN (:uris)")
    suspend fun setSelectedMany(uris: List<String>, selected: Boolean)

    @Query("UPDATE scanned_files SET safetyLevel = :level, reason = :reason, confidence = 1.0 WHERE uri = :uri")
    suspend fun setSafetyLevel(uri: String, level: SafetyLevel, reason: String)

    @Query("DELETE FROM scanned_files WHERE uri = :uri")
    suspend fun removeScannedFile(uri: String)

    @Insert
    suspend fun insertQuarantine(record: QuarantineRecordEntity): Long

    @Update
    suspend fun updateQuarantine(record: QuarantineRecordEntity)

    @Query("SELECT * FROM quarantine_records WHERE status = 'NO_LIXO' ORDER BY movedAt DESC")
    fun observeQuarantine(): Flow<List<QuarantineRecordEntity>>

    @Query("SELECT * FROM quarantine_records ORDER BY movedAt DESC")
    fun observeHistory(): Flow<List<QuarantineRecordEntity>>

    @Insert
    suspend fun insertRule(rule: UserRuleEntity)

    @Query("SELECT * FROM user_rules ORDER BY createdAt DESC")
    fun observeRules(): Flow<List<UserRuleEntity>>
}

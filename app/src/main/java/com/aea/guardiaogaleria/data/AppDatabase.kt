package com.aea.guardiaogaleria.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class DbConverters {
    @TypeConverter fun categoryToString(value: FileCategory) = value.name
    @TypeConverter fun stringToCategory(value: String) = FileCategory.valueOf(value)
    @TypeConverter fun safetyToString(value: SafetyLevel) = value.name
    @TypeConverter fun stringToSafety(value: String) = SafetyLevel.valueOf(value)
}

@Database(
    entities = [ScannedFileEntity::class, QuarantineRecordEntity::class, UserRuleEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(DbConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun guardiaoDao(): GuardiaoDao

    companion object {
        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "guardiao-galeria.db"
        ).fallbackToDestructiveMigration().build()
    }
}


package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LessonProgressEntity::class,
        TestAttemptEntity::class,
        AttemptAnswerEntity::class,
        CachedHomeSnapshotEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class FireSafetyDatabase : RoomDatabase() {
    abstract fun learningDao(): LearningDao

    companion object {
        @Volatile
        private var INSTANCE: FireSafetyDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN passingScore INTEGER NOT NULL DEFAULT 6")
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN incorrectCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN unansweredCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN testMode TEXT NOT NULL DEFAULT 'EXAM'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lesson_progress ADD COLUMN isSynced INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN deadlineAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN isServerConfirmed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN questionsJson TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE test_attempts ADD COLUMN gradedFeedbackJson TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_home_snapshots` (" +
                        "`studentId` TEXT NOT NULL, " +
                        "`profileJson` TEXT, " +
                        "`catalogJson` TEXT, " +
                        "`updatedAtMillis` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`studentId`))"
                )
            }
        }

        fun getInstance(context: Context): FireSafetyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FireSafetyDatabase::class.java,
                    "fire_safety_learning.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

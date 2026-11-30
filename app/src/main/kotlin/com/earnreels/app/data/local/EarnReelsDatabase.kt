package com.earnreels.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.earnreels.app.data.local.dao.DailyHabitSummaryDao
import com.earnreels.app.data.local.dao.FocusSessionDao
import com.earnreels.app.data.local.dao.ReelsAllowanceDao
import com.earnreels.app.data.local.dao.RewardTransactionDao
import com.earnreels.app.data.local.dao.StreakDao
import com.earnreels.app.data.local.dao.StudyGoalDao
import com.earnreels.app.data.local.dao.WorkoutLogDao
import com.earnreels.app.data.local.entity.DailyHabitSummaryEntity
import com.earnreels.app.data.local.entity.FocusSessionEntity
import com.earnreels.app.data.local.entity.ReelsAllowanceEntity
import com.earnreels.app.data.local.entity.RewardTransactionEntity
import com.earnreels.app.data.local.entity.StreakEntity
import com.earnreels.app.data.local.entity.StudyGoalEntity
import com.earnreels.app.data.local.entity.WorkoutLogEntity

@Database(
    entities = [
        FocusSessionEntity::class,
        DailyHabitSummaryEntity::class,
        WorkoutLogEntity::class,
        ReelsAllowanceEntity::class,
        RewardTransactionEntity::class,
        StreakEntity::class,
        StudyGoalEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class EarnReelsDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun dailyHabitSummaryDao(): DailyHabitSummaryDao
    abstract fun workoutLogDao(): WorkoutLogDao
    abstract fun reelsAllowanceDao(): ReelsAllowanceDao
    abstract fun rewardTransactionDao(): RewardTransactionDao
    abstract fun streakDao(): StreakDao
    abstract fun studyGoalDao(): StudyGoalDao

    companion object {
        @Volatile
        private var INSTANCE: EarnReelsDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `targetMinutes` INTEGER NOT NULL,
                        `completedMinutes` INTEGER NOT NULL,
                        `date` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): EarnReelsDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    EarnReelsDatabase::class.java,
                    "earnreels_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

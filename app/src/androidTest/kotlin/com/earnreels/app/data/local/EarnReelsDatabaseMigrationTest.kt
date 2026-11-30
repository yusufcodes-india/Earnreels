package com.earnreels.app.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EarnReelsDatabaseMigrationTest {

    @Test
    fun migrate1To2_createsStudyGoalsTableAndPreservesExistingData() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_1_to_2.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `reels_allowances` (
                                `date` TEXT NOT NULL PRIMARY KEY,
                                `currentAllowanceMinutes` INTEGER NOT NULL,
                                `totalEarnedToday` INTEGER NOT NULL,
                                `totalUsedToday` INTEGER NOT NULL,
                                `maxDailyCap` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO `reels_allowances` VALUES ('2026-11-30', 10, 15, 5, 30)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        // Handled explicitly below
                    }
                })
                .build()
        )

        val db = helper.writableDatabase
        EarnReelsDatabase.MIGRATION_1_2.migrate(db)

        // Verify v1 data survived migration
        db.query("SELECT currentAllowanceMinutes FROM reels_allowances WHERE date = '2026-11-30'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(10, cursor.getInt(0))
        }

        // Verify study_goals table exists and accepts inserts
        db.execSQL(
            "INSERT INTO `study_goals` (`title`, `targetMinutes`, `completedMinutes`, `date`, `category`, `isCompleted`) VALUES ('Algorithms', 45, 0, '2026-11-30', 'STUDY', 0)"
        )
        db.query("SELECT title, targetMinutes FROM study_goals").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Algorithms", cursor.getString(0))
            assertEquals(45, cursor.getInt(1))
        }

        db.close()
        context.deleteDatabase(dbName)
    }
}

package com.ayaan.gamblingmytime.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate1To4_preservesWholeMinuteUsageAsSeconds() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL("INSERT INTO monitored_apps VALUES ('example.app', 'Example', 30)")
            execSQL(
                "INSERT INTO daily_ledger " +
                    "(packageName, epochDay, usedMinutes, wonMinutes, lostMinutes, busted) " +
                    "VALUES ('example.app', 100, 7, 2, 1, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            4,
            true,
            DatabaseMigrations.MIGRATION_1_2,
            DatabaseMigrations.MIGRATION_2_3,
            DatabaseMigrations.MIGRATION_3_4
        )
        db.query("SELECT usedSeconds FROM daily_ledger WHERE packageName='example.app'").use {
            it.moveToFirst()
            assertEquals(420L, it.getLong(0))
        }
        db.query("SELECT COUNT(*) FROM tracking_session").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
        db.close()
    }

    @Test
    fun migrate2To4_aggregatesLegacyDuplicateLedgers() {
        helper.createDatabase(SECOND_DB, 2).apply {
            execSQL("INSERT INTO monitored_apps VALUES ('example.app', 'Example', 30)")
            execSQL(
                "INSERT INTO daily_ledger (packageName, epochDay, usedSeconds, wonMinutes, lostMinutes, busted) " +
                    "VALUES ('example.app', 100, 120, 1, 0, 0), ('example.app', 100, 180, 0, 2, 1)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            SECOND_DB,
            4,
            true,
            DatabaseMigrations.MIGRATION_2_3,
            DatabaseMigrations.MIGRATION_3_4
        )
        db.query(
            "SELECT COUNT(*), usedSeconds, wonMinutes, lostMinutes, busted " +
                "FROM daily_ledger WHERE packageName='example.app'"
        ).use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
            assertEquals(300L, it.getLong(1))
            assertEquals(1, it.getInt(2))
            assertEquals(2, it.getInt(3))
            assertEquals(1, it.getInt(4))
        }
        db.close()
    }

    companion object {
        private const val TEST_DB = "migration-1-4"
        private const val SECOND_DB = "migration-2-4"
    }
}

package com.ayaan.gamblingmytime.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {
    /** v1 stored usage in whole minutes. Preserve it exactly while moving to second precision. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE daily_ledger ADD COLUMN usedSeconds INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE daily_ledger SET usedSeconds = usedMinutes * 60")
            db.execSQL(
                "CREATE TABLE daily_ledger_new (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, packageName TEXT NOT NULL, " +
                    "epochDay INTEGER NOT NULL, usedSeconds INTEGER NOT NULL, wonMinutes INTEGER NOT NULL, " +
                    "lostMinutes INTEGER NOT NULL, busted INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO daily_ledger_new (id, packageName, epochDay, usedSeconds, wonMinutes, lostMinutes, busted) " +
                    "SELECT id, packageName, epochDay, usedSeconds, wonMinutes, lostMinutes, busted FROM daily_ledger"
            )
            db.execSQL("DROP TABLE daily_ledger")
            db.execSQL("ALTER TABLE daily_ledger_new RENAME TO daily_ledger")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE monitored_apps ADD COLUMN active INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE monitored_apps ADD COLUMN createdAtMillis INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE monitored_apps ADD COLUMN retiredAtMillis INTEGER")

            // Rebuild and aggregate any legacy race-created duplicates before adding the key.
            db.execSQL(
                "CREATE TABLE daily_ledger_new (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, packageName TEXT NOT NULL, " +
                    "epochDay INTEGER NOT NULL, usedSeconds INTEGER NOT NULL, wonMinutes INTEGER NOT NULL, " +
                    "lostMinutes INTEGER NOT NULL, busted INTEGER NOT NULL, importedSeconds INTEGER NOT NULL, " +
                    "firstUsageAtMillis INTEGER, updatedAtMillis INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO daily_ledger_new " +
                    "(packageName, epochDay, usedSeconds, wonMinutes, lostMinutes, busted, importedSeconds, firstUsageAtMillis, updatedAtMillis) " +
                    "SELECT packageName, epochDay, SUM(usedSeconds), SUM(wonMinutes), SUM(lostMinutes), " +
                    "MAX(busted), 0, NULL, 0 FROM daily_ledger GROUP BY packageName, epochDay"
            )
            db.execSQL("DROP TABLE daily_ledger")
            db.execSQL("ALTER TABLE daily_ledger_new RENAME TO daily_ledger")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_daily_ledger_packageName_epochDay " +
                    "ON daily_ledger(packageName, epochDay)"
            )

            db.execSQL("ALTER TABLE wager_history ADD COLUMN roundId TEXT")
            db.execSQL("ALTER TABLE wager_history ADD COLUMN rulesVersion INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE wager_history ADD COLUMN disclosedOdds TEXT NOT NULL DEFAULT 'legacy'")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_wager_history_roundId ON wager_history(roundId)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS global_policy (" +
                    "id INTEGER NOT NULL PRIMARY KEY, revision INTEGER NOT NULL, zoneId TEXT NOT NULL, " +
                    "pendingZoneId TEXT, pendingZoneEffectiveAtMillis INTEGER, " +
                    "lastMutationWallMillis INTEGER NOT NULL, lastMutationElapsedMillis INTEGER NOT NULL, " +
                    "lastMutationBootCount INTEGER NOT NULL, winningsCapMultiplier REAL NOT NULL, " +
                    "clockTrusted INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT OR IGNORE INTO global_policy VALUES " +
                    "(1, 0, 'UTC', NULL, NULL, 0, 0, 0, 3.0, 1)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS clock_checkpoint (" +
                    "id INTEGER NOT NULL PRIMARY KEY, wallMillis INTEGER NOT NULL, " +
                    "elapsedRealtimeMillis INTEGER NOT NULL, bootCount INTEGER NOT NULL, zoneId TEXT NOT NULL, " +
                    "trustedSinceWallMillis INTEGER NOT NULL, anomalyStartedElapsedMillis INTEGER, anomalyReason TEXT)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS policy_mutations (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, revision INTEGER NOT NULL, " +
                    "timestampMillis INTEGER NOT NULL, summary TEXT NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS protection_events (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, timestampMillis INTEGER NOT NULL, " +
                    "type TEXT NOT NULL, detail TEXT NOT NULL)"
            )
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS tracking_session (" +
                    "id INTEGER NOT NULL PRIMARY KEY, foregroundPackage TEXT, " +
                    "lastElapsedRealtimeMillis INTEGER NOT NULL, lastWallMillis INTEGER NOT NULL, " +
                    "bootCount INTEGER NOT NULL)"
            )
        }
    }
}

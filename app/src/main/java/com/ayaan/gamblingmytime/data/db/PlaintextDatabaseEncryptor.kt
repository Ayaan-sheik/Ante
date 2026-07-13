package com.ayaan.gamblingmytime.data.db

import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** One-time, rollback-safe conversion of the legacy plaintext Room database to SQLCipher. */
object PlaintextDatabaseEncryptor {
    private const val SQLITE_HEADER = "SQLite format 3\u0000"
    private const val TEMP_SUFFIX = ".encrypted.tmp"
    private const val BACKUP_SUFFIX = ".plaintext.rollback"

    fun migrateIfNeeded(context: Context, passphrase: ByteArray) {
        val source = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        if (!source.exists() || !hasPlaintextHeader(source)) return

        val target = File(source.path + TEMP_SUFFIX).apply { delete() }
        val backup = File(source.path + BACKUP_SUFFIX).apply { delete() }
        val password = passphrase.toString(Charsets.UTF_8).replace("'", "''")
        val targetPath = target.absolutePath.replace("'", "''")

        val database = SQLiteDatabase.openDatabase(
            source.absolutePath,
            "",
            null,
            SQLiteDatabase.OPEN_READWRITE,
            null
        )
        try {
            database.rawExecSQL("PRAGMA wal_checkpoint(FULL)")
            database.rawExecSQL("ATTACH DATABASE '$targetPath' AS encrypted KEY '$password'")
            database.rawQuery("SELECT sqlcipher_export('encrypted')", emptyArray()).use { it.moveToFirst() }
            database.rawExecSQL("DETACH DATABASE encrypted")
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        } finally {
            database.close()
        }

        Files.move(source.toPath(), backup.toPath(), StandardCopyOption.ATOMIC_MOVE)
        try {
            Files.move(target.toPath(), source.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (failure: Throwable) {
            Files.move(backup.toPath(), source.toPath(), StandardCopyOption.ATOMIC_MOVE)
            throw failure
        }
        source.resolveSibling(source.name + "-wal").delete()
        source.resolveSibling(source.name + "-shm").delete()
        source.resolveSibling(source.name + "-journal").delete()
    }

    fun finishVerifiedMigration(context: Context) {
        context.getDatabasePath(AppDatabase.DATABASE_NAME + BACKUP_SUFFIX).delete()
    }

    /** Restores the plaintext source if Room/SQLCipher schema validation fails after conversion. */
    fun restoreRollbackIfPresent(context: Context) {
        val source = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        val backup = context.getDatabasePath(AppDatabase.DATABASE_NAME + BACKUP_SUFFIX)
        if (!backup.exists()) return
        source.delete()
        Files.move(backup.toPath(), source.toPath(), StandardCopyOption.ATOMIC_MOVE)
        File(source.path + TEMP_SUFFIX).delete()
    }

    private fun hasPlaintextHeader(file: File): Boolean {
        if (file.length() < SQLITE_HEADER.length) return false
        val header = ByteArray(SQLITE_HEADER.length)
        file.inputStream().use { input ->
            if (input.read(header) != header.size) return false
        }
        return header.toString(Charsets.ISO_8859_1) == SQLITE_HEADER
    }
}

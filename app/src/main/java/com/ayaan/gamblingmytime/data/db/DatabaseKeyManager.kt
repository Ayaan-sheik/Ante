package com.ayaan.gamblingmytime.data.db

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Wraps the SQLCipher passphrase with a non-exportable Android Keystore key. */
object DatabaseKeyManager {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "ante.database.wrap.v1"
    private const val FILE_NAME = "ante_database_key_v1"
    private const val FORMAT_VERSION = 1

    @Synchronized
    fun getOrCreatePassphrase(context: Context): ByteArray {
        val file = context.noBackupFilesDir.resolve(FILE_NAME)
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        if (file.exists()) {
            val key = keyStore.getKey(ALIAS, null) as? SecretKey
                ?: error("Ante database key material is unavailable; refusing to reset protected state")
            DataInputStream(file.inputStream().buffered()).use { input ->
                check(input.readInt() == FORMAT_VERSION) { "Unsupported Ante key format" }
                val iv = ByteArray(input.readInt()).also(input::readFully)
                val ciphertext = ByteArray(input.readInt()).also(input::readFully)
                return Cipher.getInstance("AES/GCM/NoPadding").run {
                    init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                    doFinal(ciphertext)
                }
            }
        }

        val existingDatabase = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        if (existingDatabase.exists() && !hasLegacyPlaintextHeader(existingDatabase)) {
            error("Ante database key material is missing; refusing to replace protected state")
        }

        val key = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
        val passphrase = Base64.encode(SecureRandom().generateSeed(32), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        val encrypted = cipher.doFinal(passphrase)
        val temporary = context.noBackupFilesDir.resolve("$FILE_NAME.tmp")
        DataOutputStream(temporary.outputStream().buffered()).use { output ->
            output.writeInt(FORMAT_VERSION)
            output.writeInt(cipher.iv.size)
            output.write(cipher.iv)
            output.writeInt(encrypted.size)
            output.write(encrypted)
        }
        check(temporary.renameTo(file)) { "Unable to persist wrapped Ante database key" }
        return passphrase
    }

    private fun hasLegacyPlaintextHeader(file: java.io.File): Boolean {
        val expected = "SQLite format 3\u0000".toByteArray(Charsets.ISO_8859_1)
        if (file.length() < expected.size) return false
        val actual = ByteArray(expected.size)
        file.inputStream().use { if (it.read(actual) != actual.size) return false }
        return actual.contentEquals(expected)
    }
}

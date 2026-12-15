package com.pennywiseai.tracker.data.database

import android.content.Context
import com.pennywiseai.tracker.core.DeviceSecretBox
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.security.SecureRandom
import java.util.Base64

/**
 * The SQLCipher key for the Ledger database.
 *
 * A random 256-bit key is made once and stored sealed by a Keystore AES-GCM key
 * ([DeviceSecretBox]) in noBackupFilesDir, so the raw key never touches disk and never
 * leaves the phone. Losing the Keystore key (factory reset, a new phone) makes the
 * database unreadable by design: restore from an encrypted backup instead.
 */
internal object DatabaseEncryption {
    private const val KEY_ALIAS = "ledger_database_key"
    private const val KEY_FILE = "database.key"
    private val PLAINTEXT_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /**
     * SQLCipher's raw-key form, `x'<64 hex digits>'`: the key is used as is, with no
     * PBKDF2 run on every open (the key is already random, so stretching adds nothing).
     */
    fun passphrase(context: Context): ByteArray {
        val file = File(context.noBackupFilesDir, KEY_FILE)
        val key = if (file.exists()) {
            // Throws when the Keystore key is gone: never quietly replace the key of a live database.
            Base64.getDecoder().decode(DeviceSecretBox.open(file.readText(), KEY_ALIAS))
        } else {
            ByteArray(32).also { SecureRandom().nextBytes(it) }.also { fresh ->
                val tmp = File(file.path + ".tmp")
                tmp.writeText(DeviceSecretBox.seal(Base64.getEncoder().encodeToString(fresh), KEY_ALIAS))
                check(tmp.renameTo(file)) { "Couldn't save the database key" }
            }
        }
        return rawKey(key)
    }

    internal fun rawKey(key: ByteArray): ByteArray =
        "x'${key.joinToString("") { "%02x".format(it) }}'".toByteArray(Charsets.US_ASCII)

    /** True for a database file written without encryption (by a build before this one). */
    fun isPlaintext(db: File): Boolean {
        if (!db.exists() || db.length() < PLAINTEXT_HEADER.size) return false
        val head = ByteArray(PLAINTEXT_HEADER.size)
        db.inputStream().use { it.read(head) }
        return head.contentEquals(PLAINTEXT_HEADER)
    }

    /**
     * Encrypts a plaintext database in place. The plaintext file is replaced only after the
     * encrypted copy opens with [passphrase] and reports the same schema version; any failure
     * before that leaves the original untouched.
     */
    fun encryptInPlace(db: File, passphrase: ByteArray) {
        val encrypted = File(db.path + ".encrypting").apply { delete() }
        val key = String(passphrase, Charsets.US_ASCII)
        val version: Int
        // CREATE_IF_NECESSARY: ATTACH inherits these flags, and it must create the encrypted file.
        val plain = SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY)
        try {
            version = plain.version
            plain.execSQL("ATTACH DATABASE ? AS encrypted KEY ?", arrayOf<Any>(encrypted.path, key))
            plain.rawExecSQL("SELECT sqlcipher_export('encrypted')")
            plain.execSQL("PRAGMA encrypted.user_version = $version")
            plain.execSQL("DETACH DATABASE encrypted")
        } finally {
            plain.close()
        }
        val check = SQLiteDatabase.openDatabase(encrypted.path, key, null, SQLiteDatabase.OPEN_READONLY, null)
        try {
            check(check.version == version) { "Encrypted copy has schema ${check.version}, expected $version" }
        } finally {
            check.close()
        }
        listOf("-wal", "-shm", "-journal").forEach { File(db.path + it).delete() }
        check(encrypted.renameTo(db)) { "Couldn't replace the plaintext database" }
    }
}

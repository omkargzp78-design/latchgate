package com.omkar.latchgate

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

const val BACKUP_FORMAT_VERSION: Short = 3
const val BACKUP_PBKDF2_ITERATIONS: Int = 210_000
private const val BACKUP_SALT_BYTES = 16
private const val BACKUP_IV_BYTES = 12
private const val BACKUP_TAG_BITS = 128
private val BACKUP_MAGIC = byteArrayOf('L'.code.toByte(), 'G'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
private const val HEADER_SIZE = 4 + 2 + 4 + BACKUP_SALT_BYTES + BACKUP_IV_BYTES // 38 bytes
private const val MAX_BACKUP_BYTES = 32 * 1024 * 1024 // 32 MB safety limit

enum class BackupError(val message: String) {
    EMPTY_PASSWORD("Enter a backup password (at least 6 characters)."),
    INVALID_FORMAT("This file is not a valid .latchgate backup."),
    UNSUPPORTED_VERSION("This backup uses a newer format version than this app supports."),
    WRONG_PASSWORD_OR_CORRUPTED("Incorrect password or corrupted backup file."),
    TOO_LARGE("Backup file exceeds the safe size limit."),
    IO_ERROR("Unable to read or write the selected file.")
}

data class BackupDecryptResult(
    val payloadUtf8: String? = null,
    val formatVersion: Int = 0,
    val error: BackupError? = null
)

object BackupCrypto {
    private val rng = SecureRandom()

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            password.fill('\u0000')
        }
    }

    /**
     * Encrypts [payloadUtf8] into the portable `.latchgate` binary envelope using:
     * - PBKDF2-HMAC-SHA256 (210,000 iterations, random 128-bit salt)
     * - AES-256-GCM (random 96-bit IV, 128-bit auth tag, header bound as AAD)
     * No plaintext temporary files or device-bound Keystore keys are used.
     */
    fun encrypt(payloadUtf8: String, password: CharArray): ByteArray {
        require(password.size >= 6) { "Password must be at least 6 characters" }
        val salt = ByteArray(BACKUP_SALT_BYTES).also(rng::nextBytes)
        val iv = ByteArray(BACKUP_IV_BYTES).also(rng::nextBytes)
        val header = ByteBuffer.allocate(HEADER_SIZE).apply {
            put(BACKUP_MAGIC)
            putShort(BACKUP_FORMAT_VERSION)
            putInt(BACKUP_PBKDF2_ITERATIONS)
            put(salt)
            put(iv)
        }.array()

        val keyBytes = deriveKey(password.copyOf(), salt, BACKUP_PBKDF2_ITERATIONS)
        val plainBytes = payloadUtf8.toByteArray(Charsets.UTF_8)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(BACKUP_TAG_BITS, iv))
            cipher.updateAAD(header)
            val encrypted = cipher.doFinal(plainBytes)
            header + encrypted
        } finally {
            keyBytes.fill(0)
            plainBytes.fill(0)
        }
    }

    fun decrypt(envelope: ByteArray, password: CharArray): BackupDecryptResult {
        if (password.isEmpty()) return BackupDecryptResult(error = BackupError.EMPTY_PASSWORD)
        if (envelope.size > MAX_BACKUP_BYTES) return BackupDecryptResult(error = BackupError.TOO_LARGE)
        if (envelope.size <= HEADER_SIZE + 16) return BackupDecryptResult(error = BackupError.INVALID_FORMAT)

        for (i in BACKUP_MAGIC.indices) {
            if (envelope[i] != BACKUP_MAGIC[i]) return BackupDecryptResult(error = BackupError.INVALID_FORMAT)
        }
        val buf = ByteBuffer.wrap(envelope, 4, HEADER_SIZE - 4)
        val version = buf.short.toInt()
        if (version <= 0 || version > BACKUP_FORMAT_VERSION.toInt()) {
            return BackupDecryptResult(formatVersion = version, error = BackupError.UNSUPPORTED_VERSION)
        }
        val iterations = buf.int
        if (iterations < 10_000 || iterations > 2_000_000) {
            return BackupDecryptResult(formatVersion = version, error = BackupError.INVALID_FORMAT)
        }
        val salt = ByteArray(BACKUP_SALT_BYTES).also { buf.get(it) }
        val iv = ByteArray(BACKUP_IV_BYTES).also { buf.get(it) }
        val header = envelope.copyOfRange(0, HEADER_SIZE)
        val ciphertext = envelope.copyOfRange(HEADER_SIZE, envelope.size)

        val keyBytes = deriveKey(password.copyOf(), salt, iterations)
        var plainBytes: ByteArray? = null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(BACKUP_TAG_BITS, iv))
            cipher.updateAAD(header)
            plainBytes = cipher.doFinal(ciphertext)
            BackupDecryptResult(payloadUtf8 = String(plainBytes, Charsets.UTF_8), formatVersion = version)
        } catch (_: AEADBadTagException) {
            BackupDecryptResult(formatVersion = version, error = BackupError.WRONG_PASSWORD_OR_CORRUPTED)
        } catch (_: Exception) {
            BackupDecryptResult(formatVersion = version, error = BackupError.WRONG_PASSWORD_OR_CORRUPTED)
        } finally {
            keyBytes.fill(0)
            plainBytes?.fill(0)
        }
    }
}

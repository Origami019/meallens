package io.github.origami019.meallens.data.backup

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupFormatException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * CLB1 encrypted backup container.
 *
 * Header (38 bytes):
 * magic[4] | formatVersion[1] | kdfId[1] | iterations[4 big-endian] | salt[16] | nonce[12]
 *
 * The whole header is used as AES-GCM AAD. Ciphertext (with the 16-byte tag at the end)
 * follows the header.
 */
object BackupCrypto {
    const val MAGIC = "CLB1"
    const val FORMAT_VERSION = 1
    const val KDF_PBKDF2_HMAC_SHA256 = 1
    const val DEFAULT_ITERATIONS = 210_000
    const val SALT_SIZE = 16
    const val NONCE_SIZE = 12
    const val TAG_BITS = 128
    const val HEADER_SIZE = 38

    private val MAGIC_BYTES = byteArrayOf(
        'C'.code.toByte(),
        'L'.code.toByte(),
        'B'.code.toByte(),
        '1'.code.toByte(),
    )
    private val MIN_ITERATIONS = 1_000
    private val MAX_ITERATIONS = 5_000_000
    private val secureRandom = SecureRandom()

    data class Header(
        val iterations: Int,
        val salt: ByteArray,
        val nonce: ByteArray,
    )

    fun encrypt(
        plaintext: ByteArray,
        passphrase: CharArray,
        iterations: Int = DEFAULT_ITERATIONS,
    ): ByteArray {
        require(passphrase.isNotEmpty()) { "备份口令不能为空" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "PBKDF2 迭代次数超出范围" }

        val salt = ByteArray(SALT_SIZE).also(secureRandom::nextBytes)
        val nonce = ByteArray(NONCE_SIZE).also(secureRandom::nextBytes)
        val header = buildHeader(iterations, salt, nonce)
        val key = deriveKey(passphrase, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(TAG_BITS, nonce),
            )
            cipher.updateAAD(header)
            header + cipher.doFinal(plaintext)
        } catch (e: Exception) {
            throw BackupFormatException("无法创建备份容器", e)
        } finally {
            Arrays.fill(key, 0)
        }
    }

    fun decrypt(
        container: ByteArray,
        passphrase: CharArray,
    ): ByteArray {
        val header = parseHeader(container)
        val key = deriveKey(passphrase, header.salt, header.iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(TAG_BITS, header.nonce),
            )
            cipher.updateAAD(container, 0, HEADER_SIZE)
            cipher.doFinal(container, HEADER_SIZE, container.size - HEADER_SIZE)
        } catch (e: AEADBadTagException) {
            throw BackupFormatException("备份口令错误或文件已损坏", e)
        } catch (e: Exception) {
            throw BackupFormatException("无法读取备份容器", e)
        } finally {
            Arrays.fill(key, 0)
        }
    }

    internal fun parseHeader(container: ByteArray): Header {
        if (container.size < HEADER_SIZE + TAG_BITS / 8) {
            throw BackupFormatException("备份文件不完整")
        }
        val buffer = ByteBuffer.wrap(container, 0, HEADER_SIZE).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(4).also(buffer::get)
        if (!magic.contentEquals(MAGIC_BYTES)) {
            throw BackupFormatException("不是轻刻备份文件")
        }
        val version = buffer.get().toInt() and 0xFF
        if (version != FORMAT_VERSION) {
            throw BackupFormatException("不支持的备份格式版本：$version")
        }
        val kdf = buffer.get().toInt() and 0xFF
        if (kdf != KDF_PBKDF2_HMAC_SHA256) {
            throw BackupFormatException("不支持的密钥派生方式")
        }
        val iterations = buffer.int
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw BackupFormatException("备份头部参数无效")
        }
        val salt = ByteArray(SALT_SIZE).also(buffer::get)
        val nonce = ByteArray(NONCE_SIZE).also(buffer::get)
        return Header(iterations, salt, nonce)
    }

    fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.joinToString(separator = "") { "%02x".format(it.toInt() and 0xFF) }
    }

    private fun buildHeader(iterations: Int, salt: ByteArray, nonce: ByteArray): ByteArray {
        return ByteBuffer.allocate(HEADER_SIZE)
            .order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC_BYTES)
            .put(FORMAT_VERSION.toByte())
            .put(KDF_PBKDF2_HMAC_SHA256.toByte())
            .putInt(iterations)
            .put(salt)
            .put(nonce)
            .array()
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } catch (e: Exception) {
            throw BackupFormatException("无法派生备份密钥", e)
        } finally {
            spec.clearPassword()
        }
    }
}

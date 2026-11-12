package io.github.origami019.meallens.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoTest {
    private val passphrase = "correct horse battery staple".toCharArray()
    private val plaintext = "meal lens backup payload".toByteArray()

    @Test
    fun roundTripUsesRandomSaltAndNonce() {
        val first = BackupCrypto.encrypt(plaintext, passphrase, iterations = 2_000)
        val second = BackupCrypto.encrypt(plaintext, passphrase, iterations = 2_000)

        assertFalse(first.contentEquals(second))
        assertArrayEquals(plaintext, BackupCrypto.decrypt(first, passphrase))
        assertArrayEquals(plaintext, BackupCrypto.decrypt(second, passphrase))
    }

    @Test
    fun wrongPassphraseFails() {
        val container = BackupCrypto.encrypt(plaintext, passphrase, iterations = 2_000)
        assertFailsWithFormat {
            BackupCrypto.decrypt(container, "wrong passphrase".toCharArray())
        }
    }

    @Test
    fun tamperedHeaderFails() {
        val container = BackupCrypto.encrypt(plaintext, passphrase, iterations = 2_000)
        val tampered = container.copyOf()
        tampered[10] = (tampered[10].toInt() xor 0x01).toByte()
        assertFailsWithFormat { BackupCrypto.decrypt(tampered, passphrase) }
    }

    @Test
    fun tamperedCiphertextFails() {
        val container = BackupCrypto.encrypt(plaintext, passphrase, iterations = 2_000)
        val tampered = container.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0x01).toByte()
        assertFailsWithFormat { BackupCrypto.decrypt(tampered, passphrase) }
    }

    @Test
    fun truncatedFileFails() {
        val container = BackupCrypto.encrypt(plaintext, passphrase, iterations = 2_000)
        assertFailsWithFormat {
            BackupCrypto.decrypt(container.copyOf(container.size - 1), passphrase)
        }
    }

    @Test
    fun sha256UsesUnsignedHex() {
        // SHA-256("abc")
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertArrayEquals(
            expected.toByteArray(),
            BackupCrypto.sha256Hex("abc".toByteArray()).toByteArray(),
        )
    }

    private fun assertFailsWithFormat(block: () -> Unit) {
        try {
            block()
            fail("expected BackupFormatException")
        } catch (expected: BackupFormatException) {
            // expected
        }
    }
}

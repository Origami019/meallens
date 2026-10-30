package io.github.origami019.meallens.data.secret

/** Encrypts small secret strings before they reach DataStore. */
interface SecretCipher {
    fun encrypt(plainText: String): String

    fun decrypt(payload: String): String
}

/** Thrown without including the secret or ciphertext in the message. */
class SecretCipherException : Exception("Secret data could not be encrypted or decrypted")

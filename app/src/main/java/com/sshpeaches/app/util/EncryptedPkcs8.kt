package com.majordaftapps.sshpeaches.app.util

import java.security.SecureRandom
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers
import org.bouncycastle.asn1.pkcs.PKCS12PBEParams
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo
import org.bouncycastle.crypto.PBEParametersGenerator
import org.bouncycastle.crypto.digests.SHA1Digest
import org.bouncycastle.crypto.engines.DESedeEngine
import org.bouncycastle.crypto.generators.PKCS12ParametersGenerator
import org.bouncycastle.crypto.modes.CBCBlockCipher
import org.bouncycastle.crypto.paddings.PKCS7Padding
import org.bouncycastle.crypto.paddings.PaddedBufferedBlockCipher
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PKCS8Generator
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8EncryptorBuilder
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfoBuilder

/** A stored identity key could not be read on this device. [reason] completes "Couldn't load this key: ...". */
class KeyLoadException(val reason: String, cause: Throwable? = null) :
    Exception("Couldn't load this key: $reason", cause)

/**
 * Passphrase protection of PKCS#8 private keys ("ENCRYPTED PRIVATE KEY"), done with the bundled Bouncy Castle only.
 *
 * It used to go through whatever providers the platform had registered, by algorithm name. On Android that wrote
 * keys the app could not read back: the AES schemes were unavailable, so keys were encrypted with PKCS#12
 * SHA-1/3DES, and once an SSH connection had put the bundled provider in place they were also labelled with the
 * identifier of a different scheme. Reading then failed for every passphrase-protected key generated in the app.
 */
internal object EncryptedPkcs8 {
    private const val PBKDF2_ITERATIONS = 210_000
    private const val MAX_ITERATIONS = 10_000_000
    private const val WRONG_PASSPHRASE = "the passphrase saved for it does not open it"
    private val provider by lazy { BouncyCastleProvider() }

    /** PBES2: PBKDF2 with HMAC-SHA256, then AES-256-CBC. OpenSSL and OpenSSH read this too. */
    fun encrypt(encodedKey: ByteArray, passphrase: String): ByteArray {
        val encryptor = JceOpenSSLPKCS8EncryptorBuilder(NISTObjectIdentifiers.id_aes256_CBC)
            .setProvider(provider)
            .setRandom(SecureRandom())
            .setPRF(PKCS8Generator.PRF_HMACSHA256)
            .setIterationCount(PBKDF2_ITERATIONS)
            .setPassword(passphrase.toCharArray())
            .build()
        return PKCS8EncryptedPrivateKeyInfoBuilder(PrivateKeyInfo.getInstance(encodedKey)).build(encryptor).encoded
    }

    /** The plain PKCS#8 encoding of the key in [body]. Throws [KeyLoadException] saying why when it can't be had. */
    fun decrypt(body: ByteArray, passphrase: String?): ByteArray {
        val info = try {
            PKCS8EncryptedPrivateKeyInfo(body)
        } catch (error: Exception) {
            throw KeyLoadException("the encrypted key is damaged", error)
        }
        if (passphrase.isNullOrEmpty()) {
            throw KeyLoadException("it is protected by a passphrase, and no passphrase is saved for it")
        }
        var cipherRan = false
        var failure: Throwable? = null
        try {
            val decryptor = JceOpenSSLPKCS8DecryptorProviderBuilder().setProvider(provider).build(passphrase.toCharArray())
            val plain = info.decryptPrivateKeyInfo(decryptor).encoded
            if (isPrivateKey(plain)) return plain
            cipherRan = true
        } catch (error: Exception) {
            failure = error
            cipherRan = generateSequence<Throwable>(error) { it.cause }.take(8).any {
                it is javax.crypto.BadPaddingException || it is javax.crypto.IllegalBlockSizeException ||
                    it.message.orEmpty().contains("pad block corrupted")
            }
        }
        // Keys written by earlier versions on Android: PKCS#12 SHA-1/3DES whatever the identifier says.
        val legacy = runCatching { decryptPkcs12Sha1TripleDes(info, passphrase) }.getOrNull()
        if (legacy != null) {
            if (isPrivateKey(legacy.plain)) return legacy.plain
            cipherRan = true
        }
        if (cipherRan) throw KeyLoadException(WRONG_PASSPHRASE, failure)
        val algorithm = info.encryptionAlgorithm.algorithm.id
        throw KeyLoadException("its passphrase protection ($algorithm) is not supported", failure)
    }

    private class Decrypted(val plain: ByteArray)

    /** Null when the parameters are not PKCS#12 ones; a wrong passphrase gives bytes that are not a key. */
    private fun decryptPkcs12Sha1TripleDes(info: PKCS8EncryptedPrivateKeyInfo, passphrase: String): Decrypted? {
        val parameters = PKCS12PBEParams.getInstance(info.encryptionAlgorithm.parameters) ?: return null
        val iterations = parameters.iterations
        if (iterations.signum() <= 0 || iterations.bitLength() > 31 || iterations.toInt() > MAX_ITERATIONS) return null
        val generator = PKCS12ParametersGenerator(SHA1Digest())
        generator.init(
            PBEParametersGenerator.PKCS12PasswordToBytes(passphrase.toCharArray()),
            parameters.iv,
            iterations.toInt()
        )
        val cipher = PaddedBufferedBlockCipher(CBCBlockCipher.newInstance(DESedeEngine()), PKCS7Padding())
        cipher.init(false, generator.generateDerivedParameters(192, 64))
        val encrypted = info.encryptedData
        val out = ByteArray(cipher.getOutputSize(encrypted.size))
        return try {
            var length = cipher.processBytes(encrypted, 0, encrypted.size, out, 0)
            length += cipher.doFinal(out, length)
            Decrypted(out.copyOf(length))
        } catch (error: Exception) {
            Decrypted(ByteArray(0))
        }
    }

    private fun isPrivateKey(encoded: ByteArray): Boolean =
        encoded.isNotEmpty() && runCatching { PrivateKeyInfo.getInstance(encoded) }.getOrNull() != null
}

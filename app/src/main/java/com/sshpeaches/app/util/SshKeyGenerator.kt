package com.majordaftapps.sshpeaches.app.util

import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.bouncycastle.crypto.params.AsymmetricKeyParameter
import org.bouncycastle.crypto.params.DSAPrivateKeyParameters
import org.bouncycastle.crypto.params.DSAPublicKeyParameters
import org.bouncycastle.crypto.params.ECPrivateKeyParameters
import org.bouncycastle.crypto.params.ECPublicKeyParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.RSAKeyParameters
import org.bouncycastle.crypto.params.RSAPrivateCrtKeyParameters
import org.bouncycastle.crypto.util.OpenSSHPrivateKeyUtil
import org.bouncycastle.crypto.util.OpenSSHPublicKeyUtil
import org.bouncycastle.crypto.util.PrivateKeyFactory
import org.bouncycastle.crypto.util.PublicKeyFactory
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.math.ec.FixedPointCombMultiplier

enum class IdentityKeyAlgorithm {
    ED25519,
    RSA,
    ECDSA
}

enum class IdentityEcdsaCurve(val standardName: String) {
    P256("secp256r1"),
    P384("secp384r1"),
    P521("secp521r1")
}

data class IdentityKeyGenerationSpec(
    val algorithm: IdentityKeyAlgorithm = IdentityKeyAlgorithm.ED25519,
    val rsaBits: Int = 4096,
    val ecdsaCurve: IdentityEcdsaCurve = IdentityEcdsaCurve.P256,
    val comment: String = "",
    val keyPassphrase: String? = null
)

data class GeneratedIdentityKeyPair(
    val privateKey: String,
    val publicKey: String,
    val fingerprint: String
)

object SshKeyGenerator {
    private val bouncyCastle by lazy { BouncyCastleProvider() }

    fun generate(spec: IdentityKeyGenerationSpec): GeneratedIdentityKeyPair {
        val keyPair = when (spec.algorithm) {
            IdentityKeyAlgorithm.ED25519 -> {
                // Ask Bouncy Castle directly: until an SSH connection swaps in the bundled provider,
                // the platform's "Ed25519" generator throws "Not initialized" here, so generating a
                // key (Ed25519 is the dialog's default) failed in a fresh app session.
                KeyPairGenerator.getInstance("Ed25519", bouncyCastle).generateKeyPair()
            }
            IdentityKeyAlgorithm.RSA -> {
                KeyPairGenerator.getInstance("RSA").apply {
                    initialize(spec.rsaBits.coerceIn(2048, 8192))
                }.generateKeyPair()
            }
            IdentityKeyAlgorithm.ECDSA -> {
                KeyPairGenerator.getInstance("EC").apply {
                    initialize(ECGenParameterSpec(spec.ecdsaCurve.standardName))
                }.generateKeyPair()
            }
        }
        val privatePem = if (spec.keyPassphrase.isNullOrBlank()) {
            toPkcs8Pem(keyPair.private.encoded)
        } else {
            toEncryptedPkcs8Pem(
                encodedKey = keyPair.private.encoded,
                passphrase = spec.keyPassphrase
            )
        }
        val publicBlob = OpenSSHPublicKeyUtil.encodePublicKey(PublicKeyFactory.createKey(keyPair.public.encoded))
        val publicKey = toOpenSshPublicLine(publicBlob, spec.comment)
        val fingerprint = computeSshPublicKeyFingerprint(publicKey) ?: fallbackFingerprint(publicBlob)
        return GeneratedIdentityKeyPair(
            privateKey = privatePem,
            publicKey = publicKey,
            fingerprint = fingerprint
        )
    }

    fun derivePublicKeyFromPrivate(
        privateKeyMaterial: String,
        comment: String = "",
        passphrase: String? = null
    ): String? {
        val pem = parsePem(privateKeyMaterial) ?: return null
        val privateParams = loadPrivateKeyParameters(pem, passphrase) ?: return null

        // Bouncy Castle validates the derived public key and throws on inconsistent keys (an even RSA exponent, a DSA
        // modulus of 0); callers such as the identity editor's Save button don't catch, so this must not throw.
        val publicParams = runCatching { derivePublicParameters(privateParams) }.getOrNull() ?: return null
        val publicBlob = runCatching { OpenSSHPublicKeyUtil.encodePublicKey(publicParams) }.getOrNull() ?: return null
        return toOpenSshPublicLine(publicBlob, comment)
    }

    private fun loadPrivateKeyParameters(pem: PemBlock, passphrase: String?): AsymmetricKeyParameter? {
        return runCatching {
            when (pem.type) {
                "PRIVATE KEY" -> PrivateKeyFactory.createKey(pem.body)
                "ENCRYPTED PRIVATE KEY" -> PrivateKeyFactory.createKey(EncryptedPkcs8.decrypt(pem.body, passphrase))
                "RSA PRIVATE KEY", "EC PRIVATE KEY", "DSA PRIVATE KEY", "OPENSSH PRIVATE KEY" ->
                    OpenSSHPrivateKeyUtil.parsePrivateKeyBlob(pem.body)
                else -> null
            }
        }.getOrNull()
    }

    internal fun derivePublicParameters(privateParams: AsymmetricKeyParameter): AsymmetricKeyParameter? = when (privateParams) {
        is RSAPrivateCrtKeyParameters -> {
            RSAKeyParameters(false, privateParams.modulus, privateParams.publicExponent)
        }
        is ECPrivateKeyParameters -> {
            val q = FixedPointCombMultiplier().multiply(privateParams.parameters.g, privateParams.d)
            ECPublicKeyParameters(q, privateParams.parameters)
        }
        is DSAPrivateKeyParameters -> {
            // OpenSSH only uses 1024-bit DSA; a huge crafted modulus made modPow run for minutes on the UI thread.
            if (privateParams.parameters.p.bitLength() > MAX_DSA_MODULUS_BITS) {
                null
            } else {
                val y = privateParams.parameters.g.modPow(privateParams.x, privateParams.parameters.p)
                DSAPublicKeyParameters(y, privateParams.parameters)
            }
        }
        is Ed25519PrivateKeyParameters -> privateParams.generatePublicKey()
        else -> null
    }

    private fun toPkcs8Pem(encodedKey: ByteArray): String {
        return toPem("PRIVATE KEY", encodedKey)
    }

    // No fallback: if the key cannot be encrypted, generating fails rather than storing it without the passphrase
    // the user asked for.
    private fun toEncryptedPkcs8Pem(encodedKey: ByteArray, passphrase: String): String {
        return toPem("ENCRYPTED PRIVATE KEY", EncryptedPkcs8.encrypt(encodedKey, passphrase))
    }

    internal fun toPem(type: String, body: ByteArray): String {
        val base64 = Base64.getEncoder().encodeToString(body)
        val wrapped = base64.chunked(64).joinToString("\n")
        return buildString {
            appendLine("-----BEGIN $type-----")
            appendLine(wrapped)
            append("-----END $type-----")
        }
    }

    private fun toOpenSshPublicLine(blob: ByteArray, comment: String): String {
        val keyType = readSshString(blob) ?: "ssh-key"
        val base64 = Base64.getEncoder().encodeToString(blob)
        val suffix = comment.trim().takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
        return "$keyType $base64$suffix"
    }

    private fun readSshString(blob: ByteArray): String? {
        if (blob.size < 4) return null
        val length = ((blob[0].toInt() and 0xFF) shl 24) or
            ((blob[1].toInt() and 0xFF) shl 16) or
            ((blob[2].toInt() and 0xFF) shl 8) or
            (blob[3].toInt() and 0xFF)
        if (length <= 0 || 4 + length > blob.size) return null
        return blob.copyOfRange(4, 4 + length).toString(Charsets.UTF_8)
    }

    private fun fallbackFingerprint(blob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        return "SHA256:${Base64.getEncoder().withoutPadding().encodeToString(digest)}"
    }

    private fun parsePem(input: String): PemBlock? = PemBlock.parse(input)

    private const val MAX_DSA_MODULUS_BITS = 3072
}

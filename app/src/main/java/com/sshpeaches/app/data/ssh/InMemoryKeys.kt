package com.majordaftapps.sshpeaches.app.data.ssh

import com.majordaftapps.sshpeaches.app.util.EncryptedPkcs8
import com.majordaftapps.sshpeaches.app.util.KeyLoadException
import com.majordaftapps.sshpeaches.app.util.PemBlock
import com.majordaftapps.sshpeaches.app.util.SshKeyGenerator
import java.security.KeyFactory
import java.security.KeyPair
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.userauth.keyprovider.KeyPairWrapper
import net.schmizz.sshj.userauth.keyprovider.KeyProvider
import net.schmizz.sshj.userauth.password.PasswordUtils
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo
import org.bouncycastle.asn1.x9.X9ObjectIdentifiers
import org.bouncycastle.crypto.util.PrivateKeyFactory
import org.bouncycastle.crypto.util.SubjectPublicKeyInfoFactory
import org.bouncycastle.jce.provider.BouncyCastleProvider

/**
 * Loads a private key for sshj straight from memory. The app used to write the decrypted key to a temporary file
 * for sshj to read, which put it on disk (briefly, but in plain text) every time it logged in.
 */
internal fun SSHClient.loadPrivateKeyFromMemory(privateKey: String, passphrase: String?): KeyProvider {
    val normalized = privateKey.trim().let { if (it.endsWith("\n")) it else "$it\n" }
    val passwordFinder = passphrase?.takeIf { it.isNotBlank() }?.let { PasswordUtils.createOneOff(it.toCharArray()) }
    return loadKeys(normalized, null, passwordFinder)
}

/**
 * Loads a stored identity key for a login and opens it here, before anything is sent to the server. sshj reads a
 * key only when it first signs with it and reports a failure to do so as a failed login, which the app then showed
 * as "the server rejected the key" although the server was never asked.
 *
 * Throws [KeyLoadException] with the reason when the key cannot be read.
 */
internal fun SSHClient.loadIdentityKey(privateKey: String, publicKey: String?, passphrase: String?): KeyProvider {
    val pem = PemBlock.parse(privateKey)
    // Passphrase-protected PKCS#8 is decrypted by the app: sshj leaves that to the platform's crypto providers,
    // which on Android cannot open the keys the app has written.
    val plainPkcs8 = if (pem?.type == "ENCRYPTED PRIVATE KEY") EncryptedPkcs8.decrypt(pem.body, passphrase) else null
    val ed25519 = when {
        plainPkcs8 != null -> Ed25519IdentityKeyProvider.fromPkcs8(plainPkcs8, publicKey)
        pem?.type == "PRIVATE KEY" -> Ed25519IdentityKeyProvider.fromPkcs8(pem.body, publicKey)
        else -> null
    }
    if (ed25519 != null) return ed25519
    val pkcs8 = plainPkcs8 ?: pem?.takeIf { it.type == "PRIVATE KEY" }?.body
    if (pkcs8 != null) runCatching { pkcs8KeyProvider(pkcs8) }.getOrNull()?.let { return it }
    val material = plainPkcs8?.let { SshKeyGenerator.toPem("PRIVATE KEY", it) } ?: privateKey
    return try {
        loadPrivateKeyFromMemory(material, passphrase).also { provider ->
            provider.private
            provider.public
        }
    } catch (error: Exception) {
        throw KeyLoadException(keyLoadReason(error, hasPassphrase = !passphrase.isNullOrBlank()), error)
    }
}

/**
 * The public half of a stored private key as an OpenSSH line ("ssh-ed25519 AAAA..."), or null when the key cannot
 * be read (a wrong or missing passphrase, an unknown format). Reads every format a login can use.
 */
internal fun publicKeyLineFromPrivate(privateKey: String, passphrase: String?): String? {
    SshKeyGenerator.derivePublicKeyFromPrivate(privateKey, passphrase = passphrase)?.trim()
        ?.takeIf { it.isNotBlank() }?.let { return it }
    return runCatching {
        val public = SSHClient(DefaultConfig()).loadIdentityKey(privateKey, null, passphrase).public
        val blob = Buffer.PlainBuffer().putPublicKey(public).compactData
        "${KeyType.fromKey(public)} ${Base64.getEncoder().encodeToString(blob)}"
    }.getOrNull()
}

private val bundledProvider by lazy { BouncyCastleProvider() }

/**
 * RSA and ECDSA keys in PKCS#8, which is how the app stores the keys it generates. sshj's own PKCS#8 reader needs
 * the public key inside an EC key's encoding, which not every platform writes; here it is derived instead.
 * Null for other key types.
 */
private fun pkcs8KeyProvider(encoded: ByteArray): KeyProvider? {
    val info = PrivateKeyInfo.getInstance(encoded)
    val algorithm = when (info.privateKeyAlgorithm.algorithm) {
        PKCSObjectIdentifiers.rsaEncryption -> "RSA"
        X9ObjectIdentifiers.id_ecPublicKey -> "EC"
        else -> return null
    }
    val publicParameters = SshKeyGenerator.derivePublicParameters(PrivateKeyFactory.createKey(info)) ?: return null
    val factory = KeyFactory.getInstance(algorithm, bundledProvider)
    val privateKey = factory.generatePrivate(PKCS8EncodedKeySpec(encoded))
    val publicKey = factory.generatePublic(
        X509EncodedKeySpec(SubjectPublicKeyInfoFactory.createSubjectPublicKeyInfo(publicParameters).encoded)
    )
    return KeyPairWrapper(KeyPair(publicKey, privateKey))
}

private fun keyLoadReason(error: Throwable, hasPassphrase: Boolean): String {
    val messages = generateSequence(error) { it.cause }.take(6).mapNotNull { it.message }.toList()
    val aboutPassphrase = messages.any {
        it.contains("passphrase", ignoreCase = true) || it.contains("decrypt", ignoreCase = true) ||
            it.contains("password", ignoreCase = true)
    }
    return when {
        aboutPassphrase && !hasPassphrase -> "it is protected by a passphrase, and no passphrase is saved for it"
        aboutPassphrase -> "the passphrase saved for it does not open it"
        else -> "the app cannot read this key format" +
            messages.lastOrNull()?.take(120)?.let { " ($it)" }.orEmpty()
    }
}

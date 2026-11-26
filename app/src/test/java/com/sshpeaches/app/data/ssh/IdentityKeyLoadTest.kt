package com.majordaftapps.sshpeaches.app.data.ssh

import com.majordaftapps.sshpeaches.app.service.ConnectionFailureKind
import com.majordaftapps.sshpeaches.app.service.connectionFailureKind
import com.majordaftapps.sshpeaches.app.testkeys.ImportedKeyFixtures
import com.majordaftapps.sshpeaches.app.util.EncryptedPkcs8
import com.majordaftapps.sshpeaches.app.util.IdentityEcdsaCurve
import com.majordaftapps.sshpeaches.app.util.IdentityKeyAlgorithm
import com.majordaftapps.sshpeaches.app.util.IdentityKeyGenerationSpec
import com.majordaftapps.sshpeaches.app.util.KeyLoadException
import com.majordaftapps.sshpeaches.app.util.PemBlock
import com.majordaftapps.sshpeaches.app.util.SshKeyGenerator
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.KeyType
import org.bouncycastle.asn1.pkcs.EncryptedPrivateKeyInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Loading stored identity keys for a login. The Android-only half of this (what the platform's crypto providers
 * wrote and could not read) is covered on a device by IdentityKeyLoadDeviceTest; the keys below were written there.
 */
class IdentityKeyLoadTest {

    @Test
    fun generatedKeysLoadWithAndWithoutAPassphrase() {
        val specs = listOf(
            IdentityKeyGenerationSpec() to KeyType.ED25519,
            IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE) to KeyType.ED25519,
            IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048) to KeyType.RSA,
            IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048, keyPassphrase = PASSPHRASE) to KeyType.RSA,
            IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.ECDSA, ecdsaCurve = IdentityEcdsaCurve.P384) to KeyType.ECDSA384,
            IdentityKeyGenerationSpec(
                algorithm = IdentityKeyAlgorithm.ECDSA,
                ecdsaCurve = IdentityEcdsaCurve.P384,
                keyPassphrase = PASSPHRASE
            ) to KeyType.ECDSA384
        )
        for ((spec, expected) in specs) {
            val generated = SshKeyGenerator.generate(spec)
            val provider = client().loadIdentityKey(generated.privateKey, generated.publicKey, spec.keyPassphrase)
            assertEquals(expected, KeyType.fromKey(provider.public))
            assertEquals(expected, KeyType.fromKey(provider.private))
            assertEquals(
                generated.publicKey,
                SshKeyGenerator.derivePublicKeyFromPrivate(generated.privateKey, passphrase = spec.keyPassphrase)
            )
        }
    }

    @Test
    fun aPassphraseKeyIsWrittenAsPbes2AndNeverInThePlain() {
        val generated = SshKeyGenerator.generate(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE))
        val pem = PemBlock.parse(generated.privateKey)!!
        assertEquals("ENCRYPTED PRIVATE KEY", pem.type)
        // PBES2 (PBKDF2 + AES-256-CBC): the scheme OpenSSL writes by default.
        assertEquals(
            "1.2.840.113549.1.5.13",
            EncryptedPrivateKeyInfo.getInstance(pem.body).encryptionAlgorithm.algorithm.id
        )
    }

    @Test
    fun keysWrittenByEarlierVersionsOnAndroidLoad() {
        for ((privateKey, publicKey) in listOf(LEGACY_FRESH to LEGACY_FRESH_PUBLIC, LEGACY_SWAPPED to LEGACY_SWAPPED_PUBLIC)) {
            val provider = client().loadIdentityKey(privateKey, publicKey, PASSPHRASE)
            assertEquals(KeyType.ED25519, KeyType.fromKey(provider.public))
            assertEquals(
                publicKey,
                SshKeyGenerator.derivePublicKeyFromPrivate(privateKey, comment = "fixture", passphrase = PASSPHRASE)
            )
        }
    }

    @Test
    fun keysImportedFromSshKeygenLoadInEveryFormat() {
        for (fixture in ImportedKeyFixtures.all) {
            val provider = runCatching { client().loadIdentityKey(fixture.privateKey, null, fixture.passphrase) }
                .getOrElse { throw AssertionError("${fixture.name}: $it <- ${it.cause}", it) }
            assertEquals(fixture.name, fixture.publicKey.substringBefore(' '), KeyType.fromKey(provider.public).toString())
            assertEquals(
                fixture.name,
                fixture.publicKey.split(' ').take(2).joinToString(" "),
                publicKeyLineFromPrivate(fixture.privateKey, fixture.passphrase)
            )
            if (fixture.passphrase != null) {
                assertTrue(fixture.name, runCatching {
                    client().loadIdentityKey(fixture.privateKey, null, "not the passphrase")
                }.exceptionOrNull() is KeyLoadException)
                assertNull(fixture.name, publicKeyLineFromPrivate(fixture.privateKey, "not the passphrase"))
            }
        }
    }

    @Test
    fun aWrongOrMissingPassphraseIsReportedAsTheReason() {
        val fresh = SshKeyGenerator.generate(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE)).privateKey
        val rsa = SshKeyGenerator.generate(
            IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048, keyPassphrase = PASSPHRASE)
        ).privateKey
        for (key in listOf(fresh, rsa, LEGACY_FRESH, LEGACY_SWAPPED)) {
            assertEquals(
                "Couldn't load this key: the passphrase saved for it does not open it",
                loadFailure(key, "not the passphrase").message
            )
            assertEquals(
                "Couldn't load this key: it is protected by a passphrase, and no passphrase is saved for it",
                loadFailure(key, null).message
            )
            assertNull(SshKeyGenerator.derivePublicKeyFromPrivate(key, passphrase = "not the passphrase"))
        }
    }

    @Test
    fun aDamagedKeyIsReportedBeforeAnythingIsSentToTheServer() {
        val damaged = "-----BEGIN ENCRYPTED PRIVATE KEY-----\nAAAA\n-----END ENCRYPTED PRIVATE KEY-----"
        assertEquals("the encrypted key is damaged", loadFailure(damaged, PASSPHRASE).reason)
        val unknown = "-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----"
        assertTrue(loadFailure(unknown, null).reason.startsWith("the app cannot read this key format"))
    }

    @Test
    fun aKeyThatCannotBeLoadedIsNotALoginFailure() {
        val failure = loadFailure(LEGACY_FRESH, null)
        assertEquals(ConnectionFailureKind.KEY_UNREADABLE, failure.connectionFailureKind())
        assertEquals(ConnectionFailureKind.KEY_UNREADABLE, RuntimeException("wrapped", failure).connectionFailureKind())
    }

    @Test
    fun decryptionGivesBackExactlyWhatWasEncrypted() {
        val plain = PemBlock.parse(SshKeyGenerator.generate(IdentityKeyGenerationSpec()).privateKey)!!.body
        val encrypted = EncryptedPkcs8.encrypt(plain, PASSPHRASE)
        assertTrue(plain.contentEquals(EncryptedPkcs8.decrypt(encrypted, PASSPHRASE)))
    }

    private fun client() = SSHClient(DefaultConfig())

    private fun loadFailure(privateKey: String, passphrase: String?): KeyLoadException {
        val error = runCatching { client().loadIdentityKey(privateKey, null, passphrase) }.exceptionOrNull()
        assertTrue("expected a KeyLoadException, got $error", error is KeyLoadException)
        return error as KeyLoadException
    }

    private companion object {
        const val PASSPHRASE = "correct horse battery"

        // Test-only keys generated on an Android 16 emulator by version 1.0.0, passphrase as above: PKCS#12
        // SHA-1/3DES, the second one labelled with another scheme's identifier.
        const val LEGACY_FRESH = "-----BEGIN ENCRYPTED PRIVATE KEY-----\n" +
            "MIGBMCUGCiqGSIb3DQEMAQMwFwQQPV0TrDETIhGOeVI+ds1/7gIDAzRQBFix8qv7\n" +
            "vhC2X3JqqLBSx/7ilf546aypLauDngj8UXXvlvYP5RBIdGLuQce2MDfbC7imh7oR\n" +
            "GkRsSxRHSw5LvAfDZmldWmn2aznYWjmnYDxYJsh/dI5ouJtS\n" +
            "-----END ENCRYPTED PRIVATE KEY-----"
        const val LEGACY_FRESH_PUBLIC =
            "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIImTtl634Nmyi3C5K3Hp6cTzycpsp0g0hOCCmnualA3z fixture"
        const val LEGACY_SWAPPED = "-----BEGIN ENCRYPTED PRIVATE KEY-----\n" +
            "MIGFMCkGDisGAQQBgbAaAQIBAgEqMBcEEEBFE5JTfcf9nmQgk4EK2aoCAwM0UARY\n" +
            "XFn8CZt29gaZpOxidTpYqWgdYydbkl8IQI5mRe4XBacte8LiCK6QYdAtEGywjQJf\n" +
            "HrlcGVY4u2KpxgYrSYVfN97caZA5w0BN9uCXz/rt7LzXk1m+6V3k9Q==\n" +
            "-----END ENCRYPTED PRIVATE KEY-----"
        const val LEGACY_SWAPPED_PUBLIC =
            "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIH2vgo/NbwmRuYj3hKlSNUWDKu59Fxnej0gitwUU0dPn fixture"
    }
}

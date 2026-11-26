package com.majordaftapps.sshpeaches.app.data.ssh

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majordaftapps.sshpeaches.app.util.IdentityEcdsaCurve
import com.majordaftapps.sshpeaches.app.util.IdentityKeyAlgorithm
import com.majordaftapps.sshpeaches.app.util.IdentityKeyGenerationSpec
import com.majordaftapps.sshpeaches.app.util.KeyLoadException
import com.majordaftapps.sshpeaches.app.util.SshKeyGenerator
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.KeyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A key generated in the app must load for login on a real Android runtime, with and without a passphrase.
 * Android's own crypto providers differ from the JDK's, so the JVM unit tests cannot stand in for this.
 */
@RunWith(AndroidJUnit4::class)
class IdentityKeyLoadDeviceTest {

    @Test
    fun ed25519WithoutPassphraseLoads() = assertLoads(IdentityKeyGenerationSpec(), KeyType.ED25519)

    @Test
    fun ed25519WithPassphraseLoads() =
        assertLoads(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE), KeyType.ED25519)

    @Test
    fun ed25519WithPassphraseLoadsAfterAConnectionSwappedTheProvider() {
        SshClientProvider.installBundledBouncyCastleProvider()
        assertLoads(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE), KeyType.ED25519)
    }

    @Test
    fun rsaWithPassphraseLoads() = assertLoads(
        IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048, keyPassphrase = PASSPHRASE),
        KeyType.RSA
    )

    @Test
    fun ecdsaWithPassphraseLoads() = assertLoads(
        IdentityKeyGenerationSpec(
            algorithm = IdentityKeyAlgorithm.ECDSA,
            ecdsaCurve = IdentityEcdsaCurve.P256,
            keyPassphrase = PASSPHRASE
        ),
        KeyType.ECDSA256
    )

    @Test
    fun aPassphraseKeyIsStoredEncrypted() {
        val generated = SshKeyGenerator.generate(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE))
        assertTrue(generated.privateKey, generated.privateKey.startsWith("-----BEGIN ENCRYPTED PRIVATE KEY-----"))
    }

    @Test
    fun rsaWithoutPassphraseLoads() = assertLoads(
        IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048),
        KeyType.RSA
    )

    @Test
    fun ecdsaWithoutPassphraseLoads() = assertLoads(
        IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.ECDSA, ecdsaCurve = IdentityEcdsaCurve.P256),
        KeyType.ECDSA256
    )

    /** Keys that versions up to 1.0.0 wrote on Android, before and after a connection had swapped the provider. */
    @Test
    fun keysWrittenByEarlierVersionsLoad() {
        for ((privateKey, publicKey) in listOf(LEGACY_FRESH to LEGACY_FRESH_PUBLIC, LEGACY_SWAPPED to LEGACY_SWAPPED_PUBLIC)) {
            val provider = SSHClient(DefaultConfig()).loadIdentityKey(privateKey, publicKey, PASSPHRASE)
            assertEquals(KeyType.ED25519, KeyType.fromKey(provider.public))
            assertEquals(publicKey, SshKeyGenerator.derivePublicKeyFromPrivate(privateKey, comment = "fixture", passphrase = PASSPHRASE))
        }
    }

    @Test
    fun aWrongPassphraseIsReportedAsSuch() {
        val generated = SshKeyGenerator.generate(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE))
        val error = runCatching {
            SSHClient(DefaultConfig()).loadIdentityKey(generated.privateKey, generated.publicKey, "not the passphrase")
        }.exceptionOrNull()
        assertTrue(error.toString(), error is KeyLoadException)
        assertEquals("Couldn't load this key: the passphrase saved for it does not open it", error?.message)
    }

    /** Loads the key the way a login does. */
    private fun assertLoads(spec: IdentityKeyGenerationSpec, expected: KeyType) {
        val generated = SshKeyGenerator.generate(spec)
        val header = generated.privateKey.lineSequence().first()
        val client = SSHClient(DefaultConfig())
        val provider = runCatching {
            client.loadIdentityKey(generated.privateKey, generated.publicKey, spec.keyPassphrase)
        }.getOrElse { error ->
            throw AssertionError("Key with header $header did not load: $error <- ${error.cause}", error)
        }
        val public = provider.public
        assertNotNull(provider.private)
        assertEquals(expected, KeyType.fromKey(public))
        assertEquals(
            generated.publicKey.substringBefore(' '),
            SshKeyGenerator.derivePublicKeyFromPrivate(generated.privateKey, passphrase = spec.keyPassphrase)
                ?.substringBefore(' ')
        )
    }

    private companion object {
        const val PASSPHRASE = "correct horse battery"

        // Test-only keys generated on an Android 16 emulator by version 1.0.0, passphrase as above.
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

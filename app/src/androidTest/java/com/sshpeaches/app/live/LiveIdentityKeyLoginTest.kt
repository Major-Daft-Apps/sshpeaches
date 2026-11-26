package com.majordaftapps.sshpeaches.app.live

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.majordaftapps.sshpeaches.app.data.model.AuthMethod
import com.majordaftapps.sshpeaches.app.data.model.HostConnection
import com.majordaftapps.sshpeaches.app.data.model.Identity
import com.majordaftapps.sshpeaches.app.data.ssh.IdentityKeyInstaller
import com.majordaftapps.sshpeaches.app.data.ssh.SshClientProvider
import com.majordaftapps.sshpeaches.app.data.ssh.loadIdentityKey
import com.majordaftapps.sshpeaches.app.security.SecurityManager
import com.majordaftapps.sshpeaches.app.testkeys.ImportedKeyFixtures
import com.majordaftapps.sshpeaches.app.testutil.AppStateResetRule
import com.majordaftapps.sshpeaches.app.testutil.AppStateSeeder
import com.majordaftapps.sshpeaches.app.testutil.LiveTransportTest
import com.majordaftapps.sshpeaches.app.util.IdentityEcdsaCurve
import com.majordaftapps.sshpeaches.app.util.IdentityKeyAlgorithm
import com.majordaftapps.sshpeaches.app.util.IdentityKeyGenerationSpec
import com.majordaftapps.sshpeaches.app.util.SshKeyGenerator
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import net.schmizz.sshj.SSHClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Identity keys logging in to a real OpenSSH server from a real Android runtime: keys generated in the app and
 * keys imported from `ssh-keygen`, of each type, with and without a passphrase. Each key is stored the way the app
 * stores it, its public key is taken the way "Copy public key" takes it and put into authorized_keys over a
 * password login, and then the key alone must log in.
 *
 * Needs -e liveMoshHost/liveMoshPort/liveMoshUsername/liveMoshPassword as [LiveMoshTest] (the OpenSSH container).
 */
@RunWith(AndroidJUnit4::class)
@LiveTransportTest
class LiveIdentityKeyLoginTest {

    @get:Rule
    val appStateResetRule = AppStateResetRule()

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val sshHost: String? get() = arguments.getString("liveMoshHost")
    private val sshPort: Int get() = arguments.getString("liveMoshPort")?.toIntOrNull() ?: 22
    private val sshUser: String get() = arguments.getString("liveMoshUsername") ?: "mosher"
    private val sshPassword: String? get() = arguments.getString("liveMoshPassword")
    private val marker = "sshpeaches-keylogin-" + UUID.randomUUID().toString().take(8)

    @Before
    fun needsTheServer() {
        assumeTrue("Needs -e liveMoshHost", sshHost != null)
    }

    @After
    fun removeInstalledKeys() {
        if (sshHost == null) return
        runCatching { withPassword { exec(it, "sed -i '/$marker/d' ~/.ssh/authorized_keys") } }
    }

    @Test
    fun generatedEd25519LogsIn() = generatedKeyLogsIn(IdentityKeyGenerationSpec())

    @Test
    fun generatedEd25519WithPassphraseLogsIn() = generatedKeyLogsIn(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE))

    @Test
    fun generatedRsaLogsIn() =
        generatedKeyLogsIn(IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048))

    @Test
    fun generatedRsaWithPassphraseLogsIn() = generatedKeyLogsIn(
        IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.RSA, rsaBits = 2048, keyPassphrase = PASSPHRASE)
    )

    @Test
    fun generatedEcdsaLogsIn() {
        for (curve in IdentityEcdsaCurve.values()) {
            generatedKeyLogsIn(IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.ECDSA, ecdsaCurve = curve))
        }
    }

    @Test
    fun generatedEcdsaWithPassphraseLogsIn() = generatedKeyLogsIn(
        IdentityKeyGenerationSpec(algorithm = IdentityKeyAlgorithm.ECDSA, keyPassphrase = PASSPHRASE)
    )

    @Test
    fun importedKeysLogIn() {
        val failures = ImportedKeyFixtures.all.mapNotNull { fixture ->
            runCatching {
                val id = seed(fixture.name, fixture.privateKey, publicKey = null, passphrase = fixture.passphrase)
                val copied = IdentityKeyInstaller.publicKeyLine(id)
                assertEquals(fixture.publicKey.split(' ').take(2), copied?.split(' ')?.take(2))
                authorize(copied!!)
                assertKeyLogsIn(id)
            }.exceptionOrNull()?.let { "${fixture.name}: $it <- ${it.cause}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** "Install Key To Host" with a passphrase-protected key, then a login with it. */
    @Test
    fun installKeyToHostThenLogIn() {
        val generated = SshKeyGenerator.generate(IdentityKeyGenerationSpec(keyPassphrase = PASSPHRASE, comment = marker))
        val id = seed("install", generated.privateKey, generated.publicKey, PASSPHRASE)
        SecurityManager.storeHostPassword("key-login-host", sshPassword!!)
        // The installer only talks to a server whose host key is already known: a first session records it.
        withPassword { exec(it, "true") }
        val result = runBlocking {
            IdentityKeyInstaller.install(
                context = context,
                host = host(AuthMethod.PASSWORD).copy(hasPassword = true),
                identityId = id,
                hostPasswordOverride = sshPassword,
                identityPassphraseOverride = null
            )
        }
        assertTrue(result.message, result.success)
        // Installed without the comment that carries the marker: add the marker so the line is removed afterwards.
        withPassword { exec(it, "sed -i 's|^\\(${generated.publicKey.split(' ').take(2).joinToString(" ")}\\).*|\\1 $marker|' ~/.ssh/authorized_keys") }
        assertKeyLogsIn(id)
    }

    private fun generatedKeyLogsIn(spec: IdentityKeyGenerationSpec) {
        val generated = SshKeyGenerator.generate(spec)
        // Only the private key is stored, as for identities made before the public key was kept.
        val id = seed("generated", generated.privateKey, publicKey = null, passphrase = spec.keyPassphrase)
        val copied = IdentityKeyInstaller.publicKeyLine(id)
        assertEquals(generated.publicKey, copied)
        authorize(copied!!)
        assertKeyLogsIn(id)
    }

    private fun seed(label: String, privateKey: String, publicKey: String?, passphrase: String?): String {
        val id = UUID.randomUUID().toString()
        AppStateSeeder.seedIdentity(
            identity = Identity(
                id = id, label = label, fingerprint = "SHA256:$id",
                createdEpochMillis = System.currentTimeMillis(), hasPrivateKey = true
            ),
            privateKey = privateKey,
            publicKey = publicKey ?: "",
            keyPassphrase = passphrase
        )
        return id
    }

    private fun authorize(publicKeyLine: String) {
        val key = publicKeyLine.split(' ').take(2).joinToString(" ")
        withPassword {
            exec(it, "mkdir -p ~/.ssh && chmod 700 ~/.ssh && echo '$key $marker' >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys")
        }
    }

    private fun assertKeyLogsIn(identityId: String) {
        val client = SshClientProvider.createClient(context, host(AuthMethod.IDENTITY))
        try {
            client.connect(sshHost, sshPort)
            val provider = client.loadIdentityKey(
                SecurityManager.getIdentityKey(identityId)!!,
                SecurityManager.getIdentityPublicKey(identityId),
                SecurityManager.getIdentityKeyPassphrase(identityId)
            )
            client.authPublickey(sshUser, provider)
            assertTrue(client.isAuthenticated)
            assertEquals("key-login-ok", exec(client, "echo key-login-ok"))
        } finally {
            runCatching { client.disconnect() }
        }
    }

    private fun host(auth: AuthMethod) = HostConnection(
        id = "key-login-host", name = "key-login-host", host = sshHost!!, port = sshPort, username = sshUser,
        preferredAuth = auth
    )

    private fun <T> withPassword(block: (SSHClient) -> T): T {
        val client = SshClientProvider.createClient(context, host(AuthMethod.PASSWORD))
        try {
            client.connect(sshHost, sshPort)
            client.authPassword(sshUser, sshPassword)
            return block(client)
        } finally {
            runCatching { client.disconnect() }
        }
    }

    private fun exec(client: SSHClient, command: String): String = client.startSession().use { session ->
        val running = session.exec(command)
        val output = running.inputStream.bufferedReader().readText().trim()
        running.join(20, TimeUnit.SECONDS)
        assertEquals("exit status of: $command", 0, running.exitStatus)
        output
    }

    private companion object {
        const val PASSPHRASE = "correct horse battery"
    }
}

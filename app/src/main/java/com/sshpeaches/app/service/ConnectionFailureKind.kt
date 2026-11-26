package com.majordaftapps.sshpeaches.app.service

import com.majordaftapps.sshpeaches.app.util.KeyLoadException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import net.schmizz.sshj.common.DisconnectReason
import net.schmizz.sshj.common.SSHException
import net.schmizz.sshj.connection.channel.OpenFailException
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.userauth.UserAuthException

/** Why a connection failed, so the failure screen can say what to try. */
enum class ConnectionFailureKind(val isNetwork: Boolean = false) {
    /** The host name didn't resolve. */
    UNKNOWN_HOST(isNetwork = true),
    /** The server answered but nothing accepts connections on the port. */
    REFUSED(isNetwork = true),
    /** No answer: timeout, no route, or the phone is offline. */
    UNREACHABLE(isNetwork = true),
    /** An established connection dropped. */
    NETWORK(isNetwork = true),
    /** The server's host key was not trusted, so the connection stopped before login. */
    HOST_KEY_REJECTED,
    /** No encryption, key exchange or host key method in common: often an old server offering only legacy ones. */
    NO_COMMON_ALGORITHMS,
    /** The server rejected the password. */
    AUTH_PASSWORD,
    /** The server rejected the identity key. */
    AUTH_KEY,
    /** The host logs in with a key, but none is selected or it is missing. */
    KEY_MISSING,
    /** The identity key could not be read on this device, so the server was never asked. */
    KEY_UNREADABLE,
    /** Login was rejected and the method is unknown. */
    AUTH,
    /** SSH worked but mosh-server could not be started. */
    MOSH_SERVER
}

/** A failure whose kind is known where it is thrown. */
internal class ConnectionFailure(
    message: String,
    val kind: ConnectionFailureKind,
    cause: Throwable? = null
) : RuntimeException(message, cause)

internal fun Throwable.connectionFailureKind(): ConnectionFailureKind? {
    var current: Throwable? = this
    repeat(MAX_CAUSE_DEPTH) {
        val cause = current ?: return null
        if (cause is ConnectionFailure) return cause.kind
        if (cause is KeyLoadException) return ConnectionFailureKind.KEY_UNREADABLE
        if (cause is UserAuthException) return ConnectionFailureKind.AUTH
        // sshj's negotiation: "Unable to reach a settlement of <what>: [ours] and [theirs]".
        if (cause is TransportException && cause.message.orEmpty().startsWith("Unable to reach a settlement")) {
            return ConnectionFailureKind.NO_COMMON_ALGORITHMS
        }
        // A jump host that couldn't open the connection onwards: the next host is down or not answering, the same
        // as a refused or failed connection made directly. Unclassified, a reconnect through a jump host gave up
        // after one try while the target was only restarting.
        if (cause is OpenFailException && cause.reason == OpenFailException.Reason.CONNECT_FAILED) {
            return ConnectionFailureKind.REFUSED
        }
        if (cause is SSHException) {
            when (cause.disconnectReason) {
                DisconnectReason.CONNECTION_LOST -> return ConnectionFailureKind.NETWORK
                DisconnectReason.HOST_KEY_NOT_VERIFIABLE -> return ConnectionFailureKind.HOST_KEY_REJECTED
                DisconnectReason.UNKNOWN -> Unit
                else -> return null
            }
        }
        cause.networkFailureKind()?.let { return it }
        current = cause.cause
    }
    return null
}

/**
 * A transport failure means SSHJ can no longer safely use the underlying SSH
 * connection. Retrying an SFTP operation on that connection can corrupt the
 * protocol stream, so the SFTP session must be closed instead.
 */
internal fun Throwable.isFatalSftpTransportFailure(): Boolean {
    var current: Throwable? = this
    repeat(MAX_CAUSE_DEPTH) {
        val cause = current ?: return false
        if (cause is TransportException || cause.isSshjTransportBreakage()) return true
        current = cause.cause
    }
    return false
}

private fun Throwable.networkFailureKind(): ConnectionFailureKind? = when (this) {
    is UnknownHostException,
    is UnresolvedAddressException -> ConnectionFailureKind.UNKNOWN_HOST
    // Android reports ECONNREFUSED in the message, e.g. "isConnected failed: ECONNREFUSED (Connection refused)".
    is ConnectException ->
        if (message.orEmpty().contains("refused", ignoreCase = true)) {
            ConnectionFailureKind.REFUSED
        } else {
            ConnectionFailureKind.UNREACHABLE
        }
    is NoRouteToHostException,
    is SocketTimeoutException,
    // SSHJ's own wait for a reply (key exchange, login, opening a channel), wrapped in a TransportException or
    // ConnectionException: the server stopped answering. Unclassified, it ended a reconnect after one try (and was
    // reported as a crash) when the network was only slow or asleep. The app's prompt timeouts are a different type.
    is java.util.concurrent.TimeoutException -> ConnectionFailureKind.UNREACHABLE
    is SocketException -> ConnectionFailureKind.NETWORK
    // SSHClient.checkConnected(): the transport died between connecting and logging in or opening the shell.
    is IllegalStateException -> if (message == "Not connected") ConnectionFailureKind.NETWORK else null
    // The connection closed before the server sent its SSH banner: mobile networks and middleboxes drop connections
    // like this, and so does a server or load balancer that is restarting. Unclassified, a reconnect gave up at once.
    is TransportException ->
        if (message == "Server closed connection during identification exchange") ConnectionFailureKind.NETWORK else null
    else -> if (isSshjTransportBreakage()) ConnectionFailureKind.NETWORK else null
}

/**
 * sshj failing inside its own transport, as when its packet encoder threw ArrayIndexOutOfBoundsException while a
 * reconnecting file browser listed a folder (0.12.0, a bad mobile network): the connection's state can't be trusted
 * any more, so it's handled like a dropped one (a new connection) instead of ending the session. It is still
 * reported, as a network issue with its stack. Needs sshj's class names, which proguard-rules.pro keeps.
 */
internal fun Throwable.isSshjTransportBreakage(): Boolean =
    this is RuntimeException && this !is ConnectionFailure &&
        stackTrace.take(SSHJ_FRAMES_CHECKED).any { it.className.startsWith("net.schmizz.sshj.transport.") }

private const val SSHJ_FRAMES_CHECKED = 12

private const val MAX_CAUSE_DEPTH = 16

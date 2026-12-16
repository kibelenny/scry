package com.kibelenny.scry.atv

import java.io.Closeable
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLSocket

/**
 * Pairs this device with a TV on port 6467. Blocking; run it off the main thread.
 *
 * ```
 * AtvPairing(host, identity, "scry (Pixel 8)").use { p ->
 *     p.start()                      // the TV now shows a 6-character code
 *     val pin = p.finish(code)       // remember pin; pass it to AtvRemote
 * }
 * ```
 */
class AtvPairing(
    private val host: String,
    private val identity: ClientIdentity,
    private val clientName: String,
    private val port: Int = 6467,
    private val timeoutMs: Int = 10_000,
) : Closeable {
    private var socket: SSLSocket? = null

    /** Connects and asks the TV to show a pairing code. */
    fun start() {
        val s = openTls(host, port, identity, timeoutMs, pairing = true).also { socket = it }
        exchange(s, Polo.pairingRequest(clientName), Polo.Kind.PAIRING_ACK)
        exchange(s, Polo.options(), Polo.Kind.OPTIONS)
        exchange(s, Polo.configuration(), Polo.Kind.CONFIGURATION_ACK)
        // The code is on screen now; the user may take a while to read it.
        s.soTimeout = 0
    }

    /**
     * Sends the secret for [code]. Returns the TV certificate's SHA-256, to pin for later
     * connections. Throws [WrongCodeException] if the code doesn't match what the TV shows.
     */
    fun finish(code: String): String {
        val s = socket ?: throw IllegalStateException("Call start() first")
        val tvCert = s.tvCertificate
        val secret = pairingSecret(identity.certificate.publicKey as RSAPublicKey, tvCert.publicKey as RSAPublicKey, code)
            ?: throw WrongCodeException("That code doesn't match the one on the TV. Check it and try again.")
        s.soTimeout = timeoutMs
        try {
            exchange(s, Polo.secret(secret), Polo.Kind.SECRET_ACK)
        } catch (e: AtvException) {
            throw WrongCodeException("The TV refused the code (${e.message}).")
        }
        return tvCert.sha256()
    }

    private fun exchange(s: SSLSocket, request: ByteArray, expected: Polo.Kind) {
        s.outputStream.writeFrame(request)
        val reply = Polo.parse(s.inputStream.readFrame())
        if (reply.status != Polo.STATUS_OK) throw ProtocolException("the TV answered with status ${reply.status}")
        if (reply.kind != expected) throw ProtocolException("expected $expected, the TV sent ${reply.kind}")
    }

    override fun close() {
        socket?.close()
        socket = null
    }
}

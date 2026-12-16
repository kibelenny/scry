package com.kibelenny.scry.atv

import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/** Base class for everything this module throws. */
open class AtvException(message: String, cause: Throwable? = null) : Exception(message, cause)

class ProtocolException(message: String) : AtvException(message)

/** The TV doesn't know this client's certificate: pair first. */
class NotPairedException(cause: Throwable? = null) :
    AtvException("The TV doesn't recognise this device. Pair it again.", cause)

/** The TV presented a different certificate from the one seen when pairing. */
class UntrustedTvException(val seen: String) :
    AtvException("This isn't the TV that was paired (its certificate changed). Pair it again if it was reset.")

class WrongCodeException(message: String) : AtvException(message)

/**
 * This device's identity towards the TV: an RSA key pair and a self-signed certificate. On Android
 * the key lives in the Keystore and [keyManagers] hand it to TLS without exposing it; on the JVM it
 * comes from a PKCS#12 file.
 */
class ClientIdentity(val certificate: X509Certificate, val keyManagers: Array<KeyManager>) {
    init {
        require(certificate.publicKey is RSAPublicKey) { "The client certificate must use an RSA key" }
    }
}

/** SHA-256 of a certificate's DER bytes, lowercase hex: how scry remembers which TV it paired with. */
fun X509Certificate.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(encoded).joinToString("") { "%02x".format(it) }

/**
 * The pairing secret: SHA-256 over both public keys and the last 4 hex digits of the code. The TV
 * shows the first byte of the hash as the code's first 2 digits, which catches a mistyped code
 * before anything is sent. Returns null in that case.
 */
fun pairingSecret(client: RSAPublicKey, server: RSAPublicKey, code: String): ByteArray? =
    pairingSecret(client.modulus, client.publicExponent, server.modulus, server.publicExponent, code)

internal fun pairingSecret(cn: BigInteger, ce: BigInteger, sn: BigInteger, se: BigInteger, code: String): ByteArray? {
    val c = code.trim().uppercase()
    require(c.length == 6 && c.all { it in '0'..'9' || it in 'A'..'F' }) { "The code is 6 characters, 0-9 and A-F" }
    val md = MessageDigest.getInstance("SHA-256")
    for (n in listOf(cn, ce, sn, se)) md.update(n.unsignedBytes())
    md.update(c.substring(2).chunked(2).map { it.toInt(16).toByte() }.toByteArray())
    val digest = md.digest()
    return if ((digest[0].toInt() and 0xff) == c.substring(0, 2).toInt(16)) digest else null
}

/** Big-endian bytes without the sign byte that [BigInteger.toByteArray] may add. */
internal fun BigInteger.unsignedBytes(): ByteArray {
    val b = toByteArray()
    return if (b.size > 1 && b[0] == 0.toByte()) b.copyOfRange(1, b.size) else b
}

/** Accepts the TV's self-signed certificate; trust comes from pinning it after the handshake. */
private object AcceptTvCertificate : X509TrustManager {
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
        throw UnsupportedOperationException()
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

/**
 * @param pairing true on the pairing port, where any client may connect: a TLS failure there is a
 *   problem on this side or the network, not a missing pairing.
 */
internal fun openTls(host: String, port: Int, identity: ClientIdentity, timeoutMs: Int, pairing: Boolean = false): SSLSocket {
    val ctx = SSLContext.getInstance("TLS").apply { init(identity.keyManagers, arrayOf(AcceptTvCertificate), null) }
    val socket = ctx.socketFactory.createSocket() as SSLSocket
    try {
        socket.connect(InetSocketAddress(host, port), timeoutMs)
        socket.soTimeout = timeoutMs
        socket.startHandshake()
    } catch (e: SSLException) {
        socket.close()
        throw if (pairing) AtvException("Couldn't set up a secure connection to the TV (${e.message}).", e)
        else NotPairedException(e)
    } catch (e: Exception) {
        socket.close()
        throw e
    }
    return socket
}

internal val SSLSocket.tvCertificate: X509Certificate
    get() = session.peerCertificates.first() as X509Certificate

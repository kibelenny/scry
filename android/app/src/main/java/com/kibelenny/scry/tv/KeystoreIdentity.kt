package com.kibelenny.scry.tv

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.kibelenny.scry.atv.ClientIdentity
import java.math.BigInteger
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.security.auth.x500.X500Principal

/**
 * This phone's identity towards the TV: an RSA key created in the Android Keystore on first use,
 * with the self-signed certificate the Keystore makes for it. The private key never leaves the
 * Keystore (it can't be exported or copied to another phone); TLS signs with it in place.
 */
object KeystoreIdentity {
    // v2: v1 keys couldn't do the raw RSA operation some TVs' TLS needs; they were never paired.
    private const val ALIAS = "scry-tv-client-v2"
    private const val OLD_ALIAS = "scry-tv-client"

    fun getOrCreate(): ClientIdentity {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (ks.containsAlias(OLD_ALIAS)) ks.deleteEntry(OLD_ALIAS)
        if (!ks.containsAlias(ALIAS)) generate()
        val cert = ks.getCertificate(ALIAS) as X509Certificate
        val key = ks.getKey(ALIAS, null) as PrivateKey
        return ClientIdentity(cert, arrayOf(SingleKeyManager(cert, key)))
    }

    /** Forgets the key: every TV must be paired again afterwards. */
    fun delete() {
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
    }

    private fun generate() {
        val now = System.currentTimeMillis()
        // DECRYPT with no padding is the raw RSA private-key operation: for TLS versions and cipher
        // suites where the TLS library pads the signature itself (it then asks for RSA/ECB/NoPadding).
        // The key still can't leave the Keystore.
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(2048)
            // TLS 1.2 signs with PKCS#1 and TLS 1.3 with PSS; NONE lets the TLS stack hash itself.
            .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384,
                KeyProperties.DIGEST_SHA512)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(false)
            .setCertificateSubject(X500Principal("CN=scry"))
            .setCertificateSerialNumber(BigInteger.valueOf(now))
            .setCertificateNotBefore(Date(now - 24L * 3600 * 1000))
            .setCertificateNotAfter(Date(now + 30L * 365 * 24 * 3600 * 1000))
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply {
            initialize(spec)
            generateKeyPair()
        }
    }

    /** Offers the one Keystore key to TLS as the client certificate. */
    private class SingleKeyManager(private val cert: X509Certificate, private val key: PrivateKey) :
        X509ExtendedKeyManager() {
        override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS
        override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS
        override fun getCertificateChain(alias: String?) = arrayOf(cert)
        override fun getPrivateKey(alias: String?) = key
        override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)
        override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = null
        override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = null
    }
}

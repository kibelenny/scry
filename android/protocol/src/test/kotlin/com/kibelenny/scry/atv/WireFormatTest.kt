package com.kibelenny.scry.atv

import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** Byte-for-byte checks against androidtvremote2 0.3.3 (vectors generated with its protobuf classes). */
class WireFormatTest {
    private val v = mapOf(
        "pairingRequest" to "080210c80152170a0961747672656d6f7465120a736372792070686f6e65",
        "options" to "080210c801a201080a04080310061801",
        "configuration" to "080210c801f201080a04080310061001",
        "secret" to "080210c801c202220a20000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f",
        "configure" to "0a1c08e704121718012201312a0961747672656d6f74653205312e302e30",
        "setActive" to "120308e704",
        "pingResponse" to "4a020807",
        "keyHome" to "520408031003",
        "appLink" to "d205190a17766e642e796f75747562653a4a36526738725a3273416f",
        "imeText" to "aa0115080410091a0f0801120b080510051a056f6d6f6b61",
        "inPing" to "4204082a1001",
        "inStart" to "c202020801",
        "inConfigure" to "0a0b08ff0712060a044d695456",
        "inImeKey" to "a2011e0a18080362146f72672e736d617274747562652e737461626c6512020808",
        "inVolume" to "9203091a0178306438194001",
        "inBadSecret" to "0802109203",
        "inPairingAck" to "080210c8015a040a027476",
        "inOptions" to "080210c801a201021801",
        "inConfigAck" to "080210c801fa0100",
        "inSecretAck" to "080210c801ca02030a0101",
        "secretCode" to "DFB2C3",
        "secretDigest" to "df1d621d56a40da8669b3928e501c67c3358bac54e0288b4cf8cb2a1cd5e8577",
    )

    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun check(name: String, actual: ByteArray) = assertContentEquals(hex(v.getValue(name)), actual, name)

    @Test fun pairingMessages() {
        check("pairingRequest", Polo.pairingRequest("scry phone"))
        check("options", Polo.options())
        check("configuration", Polo.configuration())
        check("secret", Polo.secret(ByteArray(32) { it.toByte() }))
    }

    @Test fun remoteMessages() {
        check("configure", Remote.configure(0x267))
        check("setActive", Remote.setActive(0x267))
        check("pingResponse", Remote.pingResponse(7))
        check("keyHome", Remote.key(KEY_CODES.getValue("HOME"), Direction.SHORT))
        check("appLink", Remote.appLink(youtubeLink("J6Rg8rZ2sAo")))
        check("imeText", Remote.imeText(4, 9, "omoka"))
    }

    @Test fun readsPairingReplies() {
        assertEquals(Polo.Kind.PAIRING_ACK, Polo.parse(hex(v.getValue("inPairingAck"))).kind)
        assertEquals(Polo.Kind.OPTIONS, Polo.parse(hex(v.getValue("inOptions"))).kind)
        assertEquals(Polo.Kind.CONFIGURATION_ACK, Polo.parse(hex(v.getValue("inConfigAck"))).kind)
        assertEquals(Polo.Kind.SECRET_ACK, Polo.parse(hex(v.getValue("inSecretAck"))).kind)
        assertEquals(Polo.STATUS_BAD_SECRET, Polo.parse(hex(v.getValue("inBadSecret"))).status)
    }

    @Test fun readsRemoteMessages() {
        assertEquals(Remote.Incoming.Ping(42), Remote.parse(hex(v.getValue("inPing"))))
        assertEquals(Remote.Incoming.Started(true), Remote.parse(hex(v.getValue("inStart"))))
        assertEquals(Remote.Incoming.Configure(0x3ff, "MiTV"), Remote.parse(hex(v.getValue("inConfigure"))))
        assertEquals(Remote.Incoming.ImeKey(3, 8, "org.smarttube.stable"), Remote.parse(hex(v.getValue("inImeKey"))))
        assertEquals(Remote.Incoming.Volume(25, 100, true), Remote.parse(hex(v.getValue("inVolume"))))
    }

    @Test fun framingRoundTrip() {
        val big = ByteArray(300) { it.toByte() } // a two-byte length prefix
        val out = java.io.ByteArrayOutputStream()
        out.writeFrame(big); out.writeFrame(Remote.pingResponse(1))
        val input = out.toByteArray().inputStream()
        assertContentEquals(big, input.readFrame())
        assertContentEquals(Remote.pingResponse(1), input.readFrame())
        assertFailsWith<java.io.EOFException> { input.readFrame() }
    }

    @Test fun pairingSecretMatchesReference() {
        val cn = BigInteger("c3" + "5a".repeat(127), 16)
        val sn = BigInteger("f1" + "a7".repeat(127), 16)
        val e = BigInteger.valueOf(65537)
        val code = v.getValue("secretCode")
        assertContentEquals(hex(v.getValue("secretDigest")), pairingSecret(cn, e, sn, e, code))
        assertContentEquals(hex(v.getValue("secretDigest")), pairingSecret(cn, e, sn, e, code.lowercase()))
        val wrongFirstByte = "%02X".format((code.substring(0, 2).toInt(16) + 1) % 256) + code.substring(2)
        assertNull(pairingSecret(cn, e, sn, e, wrongFirstByte))
        assertFailsWith<IllegalArgumentException> { pairingSecret(cn, e, sn, e, "12345G") }
    }
}

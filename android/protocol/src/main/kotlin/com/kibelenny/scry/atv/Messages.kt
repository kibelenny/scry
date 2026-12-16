package com.kibelenny.scry.atv

/**
 * The messages scry sends and reads, from polo.proto (pairing, port 6467) and remotemessage.proto
 * (commands, port 6466). Field numbers are the ones in those files; see androidtvremote2.
 */
internal object Polo {
    private const val VERSION = 2
    const val STATUS_OK = 200
    const val STATUS_BAD_SECRET = 402
    private const val ENCODING_HEXADECIMAL = 3
    private const val ROLE_INPUT = 1
    private const val CODE_LENGTH = 6

    private fun outer(build: ProtoWriter.() -> Unit) =
        ProtoWriter().uint(1, VERSION).uint(2, STATUS_OK).apply(build).toByteArray()

    fun pairingRequest(clientName: String) = outer {
        message(10) { string(1, "atvremote"); string(2, clientName) }
    }

    fun options() = outer {
        message(20) {
            message(1) { uint(1, ENCODING_HEXADECIMAL); uint(2, CODE_LENGTH) }
            uint(3, ROLE_INPUT)
        }
    }

    fun configuration() = outer {
        message(30) {
            message(1) { uint(1, ENCODING_HEXADECIMAL); uint(2, CODE_LENGTH) }
            uint(2, ROLE_INPUT)
        }
    }

    fun secret(secret: ByteArray) = outer { message(40) { bytes(1, secret) } }

    enum class Kind { PAIRING_ACK, OPTIONS, CONFIGURATION_ACK, SECRET_ACK, OTHER }

    class Reply(val status: Int, val kind: Kind)

    fun parse(data: ByteArray): Reply {
        val m = ProtoFields(data)
        val kind = when {
            m.has(11) -> Kind.PAIRING_ACK
            m.has(20) -> Kind.OPTIONS
            m.has(31) -> Kind.CONFIGURATION_ACK
            m.has(41) -> Kind.SECRET_ACK
            else -> Kind.OTHER
        }
        return Reply(m.int(2), kind)
    }
}

/** Feature bits exchanged in remote_configure and remote_set_active. */
internal object Features {
    const val PING = 1
    const val KEY = 1 shl 1
    const val IME = 1 shl 2
    const val POWER = 1 shl 5
    const val VOLUME = 1 shl 6
    const val APP_LINK = 1 shl 9
    const val WANTED = PING or KEY or IME or POWER or VOLUME or APP_LINK
}

/** Key press direction. */
enum class Direction(internal val wire: Int) { START_LONG(1), END_LONG(2), SHORT(3) }

internal object Remote {
    fun configure(features: Int) = ProtoWriter().message(1) {
        uint(1, features)
        message(2) { uint(3, 1); string(4, "1"); string(5, "atvremote"); string(6, "1.0.0") }
    }.toByteArray()

    fun setActive(features: Int) = ProtoWriter().message(2) { uint(1, features) }.toByteArray()

    fun pingResponse(value: Int) = ProtoWriter().message(9) { uint(1, value) }.toByteArray()

    fun key(code: Int, direction: Direction) =
        ProtoWriter().message(10) { uint(1, code); uint(2, direction.wire) }.toByteArray()

    fun appLink(link: String) = ProtoWriter().message(90) { string(1, link) }.toByteArray()

    /** Replaces the focused text field's contents with [text]. */
    fun imeText(imeCounter: Int, fieldCounter: Int, text: String) = ProtoWriter().message(21) {
        uint(1, imeCounter)
        uint(2, fieldCounter)
        message(3) {
            uint(1, 1)
            message(2) {
                val end = text.codePointCount(0, text.length)
                uint(1, end); uint(2, end); string(3, text)
            }
        }
    }.toByteArray()

    /** What the TV sent, reduced to the parts scry uses. */
    sealed interface Incoming {
        data class Configure(val features: Int, val model: String) : Incoming
        data object SetActive : Incoming
        data class Ping(val value: Int) : Incoming
        data class Started(val on: Boolean) : Incoming
        data class ImeKey(val imeCounter: Int, val fieldCounter: Int, val app: String) : Incoming
        data class ImeShow(val fieldCounter: Int?) : Incoming
        data class ImeBatch(val imeCounter: Int, val fieldCounter: Int) : Incoming
        data class Volume(val level: Int, val max: Int, val muted: Boolean) : Incoming
        data object Error : Incoming
        data object Other : Incoming
    }

    fun parse(data: ByteArray): Incoming {
        val m = ProtoFields(data)
        m.message(1)?.let { return Incoming.Configure(it.int(1), it.message(2)?.string(1) ?: "") }
        if (m.has(2)) return Incoming.SetActive
        if (m.has(3)) return Incoming.Error
        m.message(8)?.let { return Incoming.Ping(it.int(1)) }
        m.message(20)?.let {
            val app = it.message(1)
            return Incoming.ImeKey(app?.int(1) ?: 0, it.message(2)?.int(1) ?: 0, app?.string(12) ?: "")
        }
        m.message(21)?.let { return Incoming.ImeBatch(it.int(1), it.int(2)) }
        m.message(22)?.let { return Incoming.ImeShow(it.message(2)?.int(1)) }
        m.message(40)?.let { return Incoming.Started(it.bool(1)) }
        m.message(50)?.let { return Incoming.Volume(it.int(7), it.int(6), it.bool(8)) }
        return Incoming.Other
    }
}

package sk.parksnow.signage.display

import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

internal class SicpFailure(val code: String) : IOException(code)

internal data class DisplayReading(val model: String, val powered: Boolean, val source: Int)

internal class SicpClient(private val host: String, private val monitorId: Int, private val port: Int = 5000) {
    fun read(): DisplayReading = DisplayReading(model(), powered(), source())

    /** SICP v1.99 §4.1.3: 0x18, 01 off / 02 on. ACK alone is not confirmation of the physical state. */
    fun setPower(on: Boolean): Boolean {
        if (!SUPPORTED_MODEL.matches(model())) throw SicpFailure("wrong_display")
        exchange(0x18, if (on) 0x02 else 0x01, response = CONTROL)
        // A powered-down Android device may stop accepting TCP. Never repeat the write.
        return try { powered() == on } catch (_: SicpFailure) { false }
    }

    fun returnToCustom(): DisplayReading {
        val before = read()
        if (!SUPPORTED_MODEL.matches(before.model)) throw SicpFailure("wrong_display")
        if (!before.powered) throw SicpFailure("display_off")
        // V1.99 §4.4.1.1 allows both source fields when they agree.
        exchange(SET_SOURCE, CUSTOM, CUSTOM, 0x01, 0x00, response = CONTROL)
        if (source() == CUSTOM) return before.copy(source = CUSTOM)
        Thread.sleep(300)
        if (source() == CUSTOM) return before.copy(source = CUSTOM)
        throw SicpFailure("source_unconfirmed")
    }

    private fun model(): String {
        val payload = exchange(MODEL, 0x00, response = MODEL)
        if (payload.size !in 2..37) throw SicpFailure("invalid_report")
        val bytes = payload.drop(1).dropLastWhile { it == 0 || it == 0x20 }
        if (bytes.isEmpty() || bytes.any { it !in 0x20..0x7e }) throw SicpFailure("invalid_report")
        return bytes.map(Int::toChar).joinToString("").trim()
    }

    private fun powered(): Boolean {
        val payload = exchange(POWER, response = POWER)
        return when (payload.singleArgument()) {
            0x01 -> false
            0x02 -> true
            else -> throw SicpFailure("invalid_report")
        }
    }

    private fun source(): Int {
        val payload = exchange(GET_SOURCE, response = GET_SOURCE)
        if (payload.size !in 2..5) throw SicpFailure("invalid_report")
        val first = payload[1]
        val second = payload.getOrElse(2) { 0 }
        // Older reports use FD as a marker. Some V1.99 sources use the second byte for a playlist.
        val current = if (first == 0xfd || first == 0) second else first
        if (current !in 1..0xfc) throw SicpFailure("invalid_report")
        if (first == CUSTOM && second != 0 && second != CUSTOM) throw SicpFailure("invalid_report")
        return current
    }

    private fun List<Int>.singleArgument(): Int {
        if (size != 2) throw SicpFailure("invalid_report")
        return this[1]
    }

    private fun exchange(vararg data: Int, response: Int): List<Int> = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), CONNECT_MS)
            socket.getOutputStream().write(SicpFrame.encode(monitorId, data))
            val input = socket.getInputStream()
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(READ_MS.toLong())
            fun nextByte(): Int {
                val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())
                if (remaining <= 0) throw SocketTimeoutException()
                socket.soTimeout = remaining.toInt()
                return input.read().also { if (it < 0) throw EOFException() }
            }
            // Some devices send a generic ACK before a GET report.
            repeat(2) {
                val frame = SicpFrame.read(monitorId, ::nextByte)
                if (frame.first() == CONTROL) {
                    when (frame.singleArgument()) {
                        ACK -> if (response == CONTROL) return frame
                        0x15 -> throw SicpFailure("display_rejected")
                        0x18 -> throw SicpFailure("command_unavailable")
                        else -> throw SicpFailure("invalid_report")
                    }
                } else {
                    if (frame.first() != response) throw SicpFailure("invalid_report")
                    return frame
                }
            }
            throw SicpFailure("invalid_report")
        }
    } catch (error: SicpFailure) {
        throw error
    } catch (_: SocketTimeoutException) {
        throw SicpFailure("display_timeout")
    } catch (_: IOException) {
        throw SicpFailure("display_connection")
    }

    companion object {
        const val CUSTOM = 0x18
        private val SUPPORTED_MODEL = Regex("55BDL4650D(?:/[A-Z0-9]{2})?", RegexOption.IGNORE_CASE)
        private const val CONTROL = 0x00
        private const val ACK = 0x06
        private const val MODEL = 0xa1
        private const val POWER = 0x19
        private const val SET_SOURCE = 0xac
        private const val GET_SOURCE = 0xad
        private const val CONNECT_MS = 900
        private const val READ_MS = 1_200
    }
}

internal object SicpFrame {
    fun encode(monitorId: Int, data: IntArray): ByteArray {
        require(monitorId in 1..255)
        require(data.size in 1..36)
        val fields = intArrayOf(data.size + 4, monitorId, 0, *data)
        return (fields + fields.reduce(Int::xor)).map(Int::toByte).toByteArray()
    }

    fun read(monitorId: Int, nextByte: () -> Int): List<Int> {
        val size = nextByte()
        if (size !in 5..40) throw SicpFailure("invalid_report")
        val frame = List(size) { if (it == 0) size else nextByte() }
        if (frame.reduce(Int::xor) != 0 || frame[1] != monitorId) throw SicpFailure("invalid_report")
        val third = frame[2]
        val offset = when {
            third == 0 && size >= 6 -> 3
            third == 1 && size == 6 && frame[3] == 0 && frame[4] == 6 -> 3 // §4.4.1.1 example ACK
            third == 0 && size == 5 && frame[3] in listOf(6, 0x15, 0x18) -> 2 // no group byte
            third in listOf(0xa1, 0x19, 0xad) -> 2 // report without group byte
            else -> throw SicpFailure("invalid_report")
        }
        return frame.subList(offset, size - 1)
    }
}

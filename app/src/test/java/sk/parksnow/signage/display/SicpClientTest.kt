package sk.parksnow.signage.display

import java.io.DataInputStream
import java.net.ServerSocket
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SicpClientTest {
    @Test
    fun encodesDocumentedReadAndAlignedCustomFields() {
        assertArrayEquals(hex("05 01 00 AD A9"), SicpFrame.encode(1, intArrayOf(0xad)))
        assertArrayEquals(
            hex("09 01 00 AC 18 18 01 00 A5"),
            SicpFrame.encode(1, intArrayOf(0xac, 0x18, 0x18, 1, 0)),
        )
    }

    @Test
    fun verifiesSourceAfterAckAndSupportsSegmentedTcpFrames() {
        val replies = probe() + listOf(
            Exchange("09 01 00 AC 18 18 01 00 A5", hex("06 01 01 00 06 00")),
            Exchange("05 01 00 AD A9", hex("06 01 00 AD 18 B2")),
        )
        withDisplay(replies) { client ->
            assertEquals(DisplayReading("55BDL4650D/00", true, 0x18), client.returnToCustom())
        }
    }

    @Test
    fun refusesOtherModelBeforeWriting() {
        withDisplay(probe("50BDL4650D")) { client ->
            assertEquals("wrong_display", assertThrows(SicpFailure::class.java, client::returnToCustom).code)
        }
    }

    @Test
    fun refusesBadChecksum() {
        val bad = Exchange("06 01 00 A1 00 A6", hex("06 01 00 A1 61 00"))
        withDisplay(listOf(bad)) { client ->
            assertEquals("invalid_report", assertThrows(SicpFailure::class.java, client::read).code)
        }
    }

    @Test
    fun reportsUnconfirmedSourceWithoutRepeatingWrite() {
        val display = probe() + listOf(
            Exchange("09 01 00 AC 18 18 01 00 A5", hex("06 01 00 00 06 01")),
            Exchange("05 01 00 AD A9", hex("06 01 00 AD 0D A7")),
            Exchange("05 01 00 AD A9", hex("06 01 00 AD 0D A7")),
        )
        withDisplay(display) { client ->
            assertEquals("source_unconfirmed", assertThrows(SicpFailure::class.java, client::returnToCustom).code)
        }
    }

    @Test fun documentedPowerOffIsWrittenOnceAndConfirmedByRead() {
        withDisplay(listOf(probe().first(),
            Exchange("06 01 00 18 01 1E", hex("06 01 00 00 06 01")),
            Exchange("05 01 00 19 1D", hex("06 01 00 19 01 1F")))) {
            assertEquals(true, it.setPower(false))
        }
    }
    @Test fun powerOnMismatchIsUnconfirmedWithoutRetry() {
        withDisplay(listOf(probe().first(),
            Exchange("06 01 00 18 02 1D", hex("06 01 00 00 06 01")),
            Exchange("05 01 00 19 1D", hex("06 01 00 19 01 1F")))) {
            assertEquals(false, it.setPower(true))
        }
    }
    @Test fun powerRejectsWrongModelWithoutWriting() {
        withDisplay(listOf(probe("OTHER").first())) {
            assertEquals("wrong_display", assertThrows(SicpFailure::class.java) { it.setPower(false) }.code)
        }
    }

    private fun probe(model: String = "55BDL4650D/00") = listOf(
        Exchange("06 01 00 A1 00 A6", SicpFrame.encode(1, intArrayOf(0xa1, *model.map(Char::code).toIntArray()))),
        Exchange("05 01 00 19 1D", hex("06 01 00 19 02 1C")),
        Exchange("05 01 00 AD A9", hex("06 01 00 AD 0D A7")),
    )

    private data class Exchange(val request: String, val reply: ByteArray)

    private fun withDisplay(exchanges: List<Exchange>, action: (SicpClient) -> Unit) {
        ServerSocket(0).use { server ->
            server.soTimeout = 2_500
            val fake = FutureTask {
                for (exchange in exchanges) {
                    server.accept().use { socket ->
                        val expected = hex(exchange.request)
                        val input = DataInputStream(socket.getInputStream())
                        val actual = ByteArray(expected.size)
                        input.readFully(actual)
                        assertArrayEquals(expected, actual)
                        val output = socket.getOutputStream()
                        output.write(exchange.reply, 0, 1)
                        output.flush()
                        Thread.sleep(12)
                        output.write(exchange.reply, 1, exchange.reply.size - 1)
                        output.flush()
                    }
                }
            }
            Thread(fake, "Fake Philips SICP").apply { isDaemon = true }.start()
            action(SicpClient("127.0.0.1", 1, server.localPort))
            fake.get(4, TimeUnit.SECONDS)
        }
    }

    private fun hex(value: String) = value.split(' ').map { it.toInt(16).toByte() }.toByteArray()
}

package com.blackbox.simulation.tcp

import org.junit.Assert.*
import org.junit.Test

class TcpBufferTest {

    @Test
    fun `buffer accepts only available bytes`() {
        val buffer = TcpBuffer(4)

        assertEquals(
            4,
            buffer.append("Hello".encodeToByteArray())
        )

        assertEquals(4, buffer.size)
        assertEquals(0, buffer.freeSpace)
    }

    @Test
    fun `peek does not remove bytes`() {
        val buffer = TcpBuffer(10)

        buffer.append("Hello".encodeToByteArray())

        assertEquals(
            "Hel",
            buffer.peek(3).decodeToString()
        )

        assertEquals(5, buffer.size)
    }

    @Test
    fun `read removes bytes in FIFO order`() {
        val buffer = TcpBuffer(10)

        buffer.append("Hello".encodeToByteArray())

        assertEquals(
            "Hel",
            buffer.read(3).decodeToString()
        )

        assertEquals(
            "lo",
            buffer.read(3).decodeToString()
        )

        assertEquals(0, buffer.size)
        assertEquals(10, buffer.freeSpace)
    }


}
package com.blackbox.simulation.tcp

import org.junit.Assert.*
import org.junit.Test

class ReassemblyBufferTest {

    @Test
    fun `out of order data waits for missing bytes`() {
        val buffer = ReassemblyBuffer(10)

        buffer.insert(
            103u,
            "DEF".encodeToByteArray(),
            100u,
            10
        )

        assertEquals(3, buffer.size)

        assertEquals(
            0,
            buffer.drain(100u, 10).size
        )

        buffer.insert(
            100u,
            "ABC".encodeToByteArray(),
            100u,
            10
        )

        assertEquals(
            "ABCDEF",
            buffer.drain(100u, 10).decodeToString()
        )

        assertEquals(0, buffer.size)
    }

    @Test
    fun `duplicate bytes are ignored`() {
        val buffer = ReassemblyBuffer(10)

        val data = "Hello".encodeToByteArray()

        assertEquals(
            5,
            buffer.insert(100u, data, 100u, 10)
        )

        assertEquals(
            0,
            buffer.insert(100u, data, 100u, 10)
        )

        assertEquals(5, buffer.size)
    }

    @Test
    fun `overlapping segments preserve existing bytes`() {
        val buffer = ReassemblyBuffer(10)

        buffer.insert(
            103u,
            "DEF".encodeToByteArray(),
            100u,
            10
        )

        buffer.insert(
            104u,
            "XXG".encodeToByteArray(),
            100u,
            10
        )

        buffer.insert(
            100u,
            "ABCDE".encodeToByteArray(),
            100u,
            10
        )

        assertEquals(
            "ABCDEFG",
            buffer.drain(100u, 10).decodeToString()
        )
    }

    @Test
    fun `bytes outside receive window are ignored`() {
        val buffer = ReassemblyBuffer(4)

        buffer.insert(
            98u,
            "xxABCDEF".encodeToByteArray(),
            100u,
            4
        )

        assertEquals(
            "ABCD",
            buffer.drain(100u, 4).decodeToString()
        )
    }

    @Test
    fun `reassembly works across sequence wrap around`() {
        val buffer = ReassemblyBuffer(4)

        val start = UInt.MAX_VALUE - 1u

        buffer.insert(
            0u,
            "CD".encodeToByteArray(),
            start,
            4
        )

        buffer.insert(
            start,
            "AB".encodeToByteArray(),
            start,
            4
        )

        assertEquals(
            "ABCD",
            buffer.drain(start, 4).decodeToString()
        )
    }
}
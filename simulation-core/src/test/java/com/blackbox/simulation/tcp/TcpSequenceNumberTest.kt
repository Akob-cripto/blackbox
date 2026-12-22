package com.blackbox.simulation.tcp

import org.junit.Assert.*
import org.junit.Test

class TcpSequenceNumberTest {

    @Test
    fun `sequence number wraps around`() {
        assertEquals(
            0u,
            TcpSequenceNumber.add(UInt.MAX_VALUE, 1u)
        )
    }

    @Test
    fun `distance works across wrap around`() {
        assertEquals(
            3u,
            TcpSequenceNumber.distance(
                UInt.MAX_VALUE - 1u,
                1u
            )
        )
    }

    @Test
    fun `comparison works across wrap around`() {
        assertTrue(
            TcpSequenceNumber.isBefore(
                UInt.MAX_VALUE, 0u
            )
        )

        assertTrue(
            TcpSequenceNumber.isAfter(
                0u, UInt.MAX_VALUE
            )
        )
    }

    @Test
    fun `equal numbers are not strictly before`() {
        assertFalse(
            TcpSequenceNumber.isBefore(100u, 100u)
        )
    }

    @Test
    fun `range can cross zero`() {
        assertTrue(
            TcpSequenceNumber.isInClosedRange(
                0u,
                UInt.MAX_VALUE - 1u,
                2u
            )
        )
    }

    @Test
    fun `half range comparison is ambiguous`() {
        assertFalse(
            TcpSequenceNumber.isBefore(
                0u, 0x80000000u
            )
        )

        assertFalse(
            TcpSequenceNumber.isAfter(
                0u, 0x80000000u
            )
        )
    }
}
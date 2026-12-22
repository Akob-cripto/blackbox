package com.blackbox.simulation.tcp

import org.junit.Assert.*
import org.junit.Test

class RetransmissionQueueTest {

    private fun segment(
        seq: UInt,
        data: String
    ): TcpSegment {
        return TcpSegment(
            sequenceNumber = seq,
            ack = true,
            payload = data.encodeToByteArray()
        )
    }

    @Test
    fun `fully acknowledged segment is removed`() {
        val queue = RetransmissionQueue()

        queue.add(segment(101u, "Hello"))

        val result = queue.acknowledge(106u)

        assertEquals(5, result!!.payloadBytes)
        assertTrue(queue.isEmpty())
    }

    @Test
    fun `cumulative ACK removes multiple segments`() {
        val queue = RetransmissionQueue()

        queue.add(segment(101u, "Hello"))
        queue.add(segment(106u, "World"))

        val result = queue.acknowledge(111u)

        assertEquals(10, result!!.payloadBytes)
        assertTrue(queue.isEmpty())
    }

    @Test
    fun `partial ACK preserves unacknowledged bytes`() {
        val queue = RetransmissionQueue()

        queue.add(segment(101u, "Hello"))
        queue.add(segment(106u, "World"))

        val result = queue.acknowledge(108u)

        assertEquals(7, result!!.payloadBytes)
        assertEquals(1, queue.size)

        val remaining = queue.oldest()!!

        assertEquals(108u, remaining.sequenceNumber)

        assertEquals(
            "rld",
            remaining.payload.decodeToString()
        )
    }

    @Test
    fun `invalid ACK does not modify queue`() {
        val queue = RetransmissionQueue()

        queue.add(segment(101u, "Hello"))

        assertNull(queue.acknowledge(200u))
        assertEquals(1, queue.size)
    }

    @Test
    fun `partial ACK works across wrap around`() {
        val queue = RetransmissionQueue()

        queue.add(
            segment(UInt.MAX_VALUE - 1u, "ABCD")
        )

        val result = queue.acknowledge(0u)

        assertEquals(2, result!!.payloadBytes)
        assertEquals(0u, queue.oldest()!!.sequenceNumber)

        assertEquals(
            "CD",
            queue.oldest()!!.payload.decodeToString()
        )
    }
}
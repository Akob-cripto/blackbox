package com.blackbox.simulation.tcp

class RetransmissionQueue {

    private val segments = ArrayDeque<TcpSegment>()

    data class AckResult(
        val sequenceLength: UInt,
        val payloadBytes: Int
    )

    val size: Int
        get() = segments.size

    fun isEmpty(): Boolean {
        return segments.isEmpty()
    }

    fun oldest(): TcpSegment? {
        return segments.firstOrNull()
    }

    fun getSegments(): List<TcpSegment> {
        return segments.toList()
    }

    fun clear() {
        segments.clear()
    }

    fun add(segment: TcpSegment) {
        require(segment.sequenceLength > 0u)
        require(
            segment.sequenceLength <
                    TcpSequenceNumber.HALF_RANGE
        )
        require(!segment.rst)

        val last = segments.lastOrNull()

        if (last != null) {
            val expectedSequence =
                last.sequenceNumber + last.sequenceLength

            require(
                segment.sequenceNumber == expectedSequence
            )

            val end =
                segment.sequenceNumber +
                        segment.sequenceLength

            val totalLength = TcpSequenceNumber.distance(
                segments.first().sequenceNumber,
                end
            )

            require(
                totalLength < TcpSequenceNumber.HALF_RANGE
            )
        }

        segments.addLast(segment)
    }

    fun acknowledge(ackNumber: UInt): AckResult? {

        val first = segments.firstOrNull() ?: return null

        val last = segments.last()

        val end =
            last.sequenceNumber + last.sequenceLength

        if (!TcpSequenceNumber.isInClosedRange(
                ackNumber,
                first.sequenceNumber,
                end
            )
        ) return null

        val acknowledgedLength =
            TcpSequenceNumber.distance(
                first.sequenceNumber,
                ackNumber
            )

        var remaining = acknowledgedLength

        var acknowledgedPayloadBytes = 0

        while (remaining > 0u) {
            val segment = segments.removeFirst()

            if (remaining >= segment.sequenceLength) {
                remaining -= segment.sequenceLength

                acknowledgedPayloadBytes +=
                    segment.payloadSize
            } else {
                val consumedSyn =
                    if (segment.syn) 1u else 0u

                val consumedPayload = minOf(
                    segment.payloadSize,
                    (remaining - consumedSyn).toInt()
                )

                acknowledgedPayloadBytes += consumedPayload

                val remainingSegment = TcpSegment(
                    sequenceNumber = ackNumber,
                    acknowledgmentNumber =
                        segment.acknowledgmentNumber,
                    syn = false,
                    ack = segment.ack,
                    fin = segment.fin,
                    rst = segment.rst,
                    windowSize = segment.windowSize,
                    payload = segment.payload.copyOfRange(
                        consumedPayload,
                        segment.payloadSize
                    )
                )

                segments.addFirst(remainingSegment)

                remaining = 0u
            }
        }

        return AckResult(
            sequenceLength = acknowledgedLength,
            payloadBytes = acknowledgedPayloadBytes
        )
    }
}
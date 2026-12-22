package com.blackbox.simulation.tcp

object TcpSequenceNumber {

    val HALF_RANGE = 0x80000000u

    fun add(sequence: UInt, length: UInt): UInt {
        return sequence + length
    }

    fun distance(from: UInt, to: UInt): UInt {
        return to - from
    }

    fun isBefore(a: UInt, b: UInt): Boolean {
        val difference = distance(a, b)

        return difference != 0u &&
                difference < HALF_RANGE
    }

    fun isAfter(a: UInt, b: UInt): Boolean {
        return isBefore(b, a)
    }

    fun isBeforeOrEqual(a: UInt, b: UInt): Boolean {
        return a == b || isBefore(a, b)
    }

    fun isInClosedRange(
        value: UInt,
        start: UInt,
        end: UInt
    ): Boolean {
        val length = distance(start, end)

        require(length < HALF_RANGE)

        return distance(start, value) <= length
    }
}
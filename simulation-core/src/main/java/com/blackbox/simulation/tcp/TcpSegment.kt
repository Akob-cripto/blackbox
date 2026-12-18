package com.blackbox.simulation.tcp

class TcpSegment(
    val sequenceNumber: UInt,
    val acknowledgmentNumber: UInt = 0u,
    val syn: Boolean = false,
    val ack: Boolean = false,
    val fin: Boolean = false,
    val rst: Boolean = false,
    val windowSize: Int = 4096,
    payload: ByteArray = byteArrayOf()
) {
    private val data = payload.copyOf()

    val payload: ByteArray
        get() = data.copyOf()

    val payloadSize: Int
        get() = data.size

    val sequenceLength: UInt
        get() = data.size.toUInt() +
                (if (syn) 1u else 0u) +
                (if (fin) 1u else 0u)

    init {
        require(windowSize in 0..65535)
    }
}
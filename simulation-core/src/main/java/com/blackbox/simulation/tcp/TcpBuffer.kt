package com.blackbox.simulation.tcp

class TcpBuffer(val capacity: Int) {

    private val bytes = ArrayDeque<Byte>()

    init {
        require(capacity >= 0)
    }

    val size: Int
        get() = bytes.size

    val freeSpace: Int
        get() = capacity - size

    fun append(data: ByteArray): Int {
        val accepted = minOf(data.size, freeSpace)

        repeat(accepted) {
            bytes.addLast(data[it])
        }

        return accepted
    }

    fun peek(maxBytes: Int): ByteArray {
        require(maxBytes >= 0)

        val count = minOf(maxBytes, size)

        return ByteArray(count) {
            bytes[it]
        }
    }

    fun discard(count: Int) {
        require(count in 0..size)

        repeat(count) {
            bytes.removeFirst()
        }
    }

    fun read(maxBytes: Int): ByteArray {
        val data = peek(maxBytes)

        discard(data.size)

        return data
    }

    fun clear() {
        bytes.clear()
    }
}
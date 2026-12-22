package com.blackbox.simulation.tcp

class ReassemblyBuffer(
    private val capacity: Int
) {
    private val bytes = HashMap<UInt, Byte>()

    init {
        require(capacity in 0..65535)
    }

    val size: Int
        get() = bytes.size

    fun insert(
        sequenceNumber: UInt,
        data: ByteArray,
        expectedSequence: UInt,
        windowSize: Int
    ): Int {
        require(windowSize in 0..capacity)

        var accepted = 0

        for (i in data.indices) {

            val sequence = sequenceNumber + i.toUInt()

            val offset = TcpSequenceNumber.distance(
                expectedSequence,
                sequence
            )

            if (offset >= windowSize.toUInt()) {
                continue
            }

            if (!bytes.containsKey(sequence)) {
                check(bytes.size < capacity)

                bytes[sequence] = data[i]
                accepted++
            }
        }

        return accepted
    }

    fun drain(
        expectedSequence: UInt,
        maxBytes: Int
    ): ByteArray {
        require(maxBytes >= 0)

        val result = ByteArray(
            minOf(maxBytes, size)
        )

        var count = 0

        while (count < result.size) {

            val sequence =
                expectedSequence + count.toUInt()

            val value = bytes.remove(sequence)
                ?: break

            result[count] = value

            count++
        }

        return result.copyOf(count)
    }

    fun clear() {
        bytes.clear()
    }
}
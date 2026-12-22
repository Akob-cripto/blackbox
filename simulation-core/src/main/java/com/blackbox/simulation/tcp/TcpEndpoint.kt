package com.blackbox.simulation.tcp

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.engine.SimulationEvent
import com.blackbox.simulation.network.NetworkEndpoint
import com.blackbox.simulation.network.VirtualNetwork

class TcpEndpoint(
    private val engine: SimulationEngine,
    private val network: VirtualNetwork<TcpSegment>,
    private val initialSequenceNumber: UInt,
    private val receiveWindow: Int = 4096,
    private val initialRto: Long = 1000L,
    private val maxRetransmissions: Int = 5,
    private val sendBufferCapacity: Int = 8192,
    private val maxSegmentSize: Int = 1024
) : NetworkEndpoint<TcpSegment> {

    private val reassemblyBuffer =
        ReassemblyBuffer(receiveWindow)

    val reassemblyBufferSize: Int
        get() = reassemblyBuffer.size

    val receiveMemoryUsed: Int
        get() = receiveBuffer.size +
                reassemblyBuffer.size

    private val sendBuffer = TcpBuffer(sendBufferCapacity)

    private val receiveBuffer = TcpBuffer(receiveWindow)

    val sendBufferSize: Int
        get() = sendBuffer.size

    val receiveBufferSize: Int
        get() = receiveBuffer.size

    private var peerWindowRightEdge = 0u

    private val advertisedWindow: Int
        get() = receiveBuffer.freeSpace

    private val retransmissionQueue = RetransmissionQueue()

    val unacknowledgedSegmentCount: Int
        get() = retransmissionQueue.size


    private var timeoutEvent: SimulationEvent? = null

    private var currentRto = initialRto

    private var retransmissionCount = 0

    var state = TcpState.CLOSED
        private set

    var sndUna = initialSequenceNumber
        private set

    var sndNxt = initialSequenceNumber
        private set

    var rcvNxt = 0u
        private set

    private lateinit var peer: TcpEndpoint

    init {
        require(receiveWindow in 0..65535)
        require(initialRto in 1L..60_000L)
        require(maxRetransmissions >= 0)
        require(sendBufferCapacity > 0)
        require(maxSegmentSize in 1..65535)
    }

    fun listen(peer: TcpEndpoint) {
        check(state == TcpState.CLOSED)

        this.peer = peer
        state = TcpState.LISTEN
    }

    fun connect(peer: TcpEndpoint) {
        check(state == TcpState.CLOSED)

        this.peer = peer

        val segment = TcpSegment(
            sequenceNumber = sndNxt,
            syn = true,
            windowSize = advertisedWindow
        )

        sndNxt += segment.sequenceLength
        state = TcpState.SYN_SENT

        sendReliably(segment)
    }

    override fun receive(data: TcpSegment) {
        when (state) {
            TcpState.LISTEN -> handleListen(data)
            TcpState.SYN_SENT -> handleSynSent(data)
            TcpState.SYN_RECEIVED -> handleSynReceived(data)
            TcpState.ESTABLISHED -> handleEstablished(data)
            TcpState.CLOSED -> Unit
        }
    }

    private fun handleListen(segment: TcpSegment) {
        if (!segment.syn || segment.ack ||
            segment.rst || segment.fin ||
            segment.payloadSize != 0
        ) return


        rcvNxt = segment.sequenceNumber + 1u

        val response = TcpSegment(
            sequenceNumber = sndNxt,
            acknowledgmentNumber = rcvNxt,
            syn = true,
            ack = true,
            windowSize = advertisedWindow
        )

        sndNxt += response.sequenceLength
        state = TcpState.SYN_RECEIVED

        sendReliably(response)
    }

    private fun handleSynSent(segment: TcpSegment) {
        if (!segment.syn || !segment.ack ||
            segment.rst || segment.fin ||
            segment.payloadSize != 0
        ) return

        if (segment.acknowledgmentNumber != sndNxt) return

        peerWindowRightEdge =
            segment.acknowledgmentNumber +
                    segment.windowSize.toUInt()

        sndUna = segment.acknowledgmentNumber
        rcvNxt = segment.sequenceNumber + 1u

        clearRetransmission() // Отменяем таймер SYN

        state = TcpState.ESTABLISHED

        sendAck()
    }

    private fun handleSynReceived(segment: TcpSegment) {
        if (!segment.ack || segment.syn ||
            segment.rst || segment.fin
        ) return

        if (segment.acknowledgmentNumber != sndNxt) return
        if (segment.sequenceNumber != rcvNxt) return

        peerWindowRightEdge =
            segment.acknowledgmentNumber +
                    segment.windowSize.toUInt()

        sndUna = segment.acknowledgmentNumber

        clearRetransmission()

        state = TcpState.ESTABLISHED

        if (segment.payloadSize > 0) {
            handleData(segment)
        }
    }

    private fun send(segment: TcpSegment) {
        network.send(peer, segment)
    }

    private fun clearRetransmission() {
        cancelTimeout()

        retransmissionQueue.clear()

        retransmissionCount = 0
        currentRto = initialRto
    }

    private fun handleTimeout() {
        timeoutEvent = null

        val segment = retransmissionQueue.oldest()
            ?: return

        if (retransmissionCount >= maxRetransmissions) {
            clearRetransmission()
            state = TcpState.CLOSED
            return
        }

        retransmissionCount++

        send(segment)

        currentRto = minOf(
            currentRto * 2,
            60_000L
        )

        scheduleTimeout()
    }

    private fun scheduleTimeout() {
        check(timeoutEvent == null)
        check(!retransmissionQueue.isEmpty())

        timeoutEvent = engine.schedule(currentRto) {
            handleTimeout()
        }
    }

    private fun cancelTimeout() {
        timeoutEvent?.let {
            engine.cancel(it)
        }

        timeoutEvent = null
    }

    private fun sendReliably(segment: TcpSegment) {

        val wasEmpty = retransmissionQueue.isEmpty()

        retransmissionQueue.add(segment)

        send(segment)

        if (wasEmpty) {
            scheduleTimeout()
        }
    }

    private fun handleEstablished(segment: TcpSegment) {

        if (segment.rst || segment.fin || !segment.ack) {
            return
        }

        if (segment.syn) {
            if (
                segment.payloadSize == 0 &&
                segment.sequenceNumber + 1u == rcvNxt &&
                segment.acknowledgmentNumber ==
                initialSequenceNumber + 1u
            ) {
                sendAck()
            }

            return
        }

        handleAcknowledgment(segment)

        if (segment.payloadSize > 0) {
            handleData(segment)
        }

        trySendNext()
    }

    private fun handleAcknowledgment(segment: TcpSegment) {

        val ackNumber = segment.acknowledgmentNumber

        if (!TcpSequenceNumber.isInClosedRange(
                ackNumber,
                sndUna,
                sndNxt
            )
        ) return

        val newRightEdge =
            ackNumber + segment.windowSize.toUInt()

        if (TcpSequenceNumber.isBeforeOrEqual(
                peerWindowRightEdge,
                newRightEdge
            )
        ) {
            peerWindowRightEdge = newRightEdge
        }

        if (ackNumber == sndUna) return

        val result = checkNotNull(
            retransmissionQueue.acknowledge(ackNumber)
        )

        sendBuffer.discard(result.payloadBytes)

        sndUna = ackNumber

        cancelTimeout()

        retransmissionCount = 0

        if (retransmissionQueue.isEmpty()) {
            currentRto = initialRto
        } else {
            scheduleTimeout()
        }
    }

    private fun handleData(segment: TcpSegment) {

        reassemblyBuffer.insert(
            sequenceNumber = segment.sequenceNumber,
            data = segment.payload,
            expectedSequence = rcvNxt,
            windowSize = advertisedWindow
        )

        val contiguousData = reassemblyBuffer.drain(
            expectedSequence = rcvNxt,
            maxBytes = receiveBuffer.freeSpace
        )

        val accepted = receiveBuffer.append(
            contiguousData
        )

        check(accepted == contiguousData.size)
        check(receiveMemoryUsed <= receiveWindow)

        rcvNxt += accepted.toUInt()

        sendAck()
    }


    fun readData(maxBytes: Int): ByteArray {
        val data = receiveBuffer.read(maxBytes)

        if (data.isNotEmpty() &&
            state == TcpState.ESTABLISHED
        ) {
            sendAck()
        }

        return data
    }

    fun getReceivedData(): ByteArray {
        return receiveBuffer.peek(receiveBuffer.size)
    }

    fun sendData(data: ByteArray): Int {
        check(state == TcpState.ESTABLISHED)

        val accepted = sendBuffer.append(data)

        trySendNext()

        return accepted
    }

    private fun trySendNext() {

        if (state != TcpState.ESTABLISHED) return

        while (true) {

            val bytesInFlight = TcpSequenceNumber.distance(
                sndUna,
                sndNxt
            )

            check(bytesInFlight <= sendBuffer.size.toUInt())

            val offset = bytesInFlight.toInt()

            val unsentBytes = sendBuffer.size - offset

            if (unsentBytes == 0) return

            val availableWindow = TcpSequenceNumber.distance(
                sndNxt,
                peerWindowRightEdge
            )

            if (availableWindow == 0u ||
                availableWindow > 65535u
            ) return

            val count = minOf(
                unsentBytes,
                availableWindow.toInt(),
                maxSegmentSize
            )

            val segment = TcpSegment(
                sequenceNumber = sndNxt,
                acknowledgmentNumber = rcvNxt,
                ack = true,
                windowSize = advertisedWindow,
                payload = sendBuffer.peek(
                    maxBytes = count,
                    offset = offset
                )
            )

            sndNxt += segment.sequenceLength

            sendReliably(segment)
        }
    }

    private fun sendAck() {
        send(
            TcpSegment(
                sequenceNumber = sndNxt,
                acknowledgmentNumber = rcvNxt,
                ack = true,
                windowSize = advertisedWindow
            )
        )
    }
}
package com.blackbox.simulation.tcp

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.engine.SimulationEvent
import com.blackbox.simulation.network.NetworkEndpoint
import com.blackbox.simulation.network.VirtualNetwork
import java.io.ByteArrayOutputStream

class TcpEndpoint(
    private val engine: SimulationEngine,
    private val network: VirtualNetwork<TcpSegment>,
    private val initialSequenceNumber: UInt,
    private val receiveWindow: Int = 4096,
    private val initialRto: Long = 1000L,
    private val maxRetransmissions: Int = 5
) : NetworkEndpoint<TcpSegment> {

    private val receivedData = ByteArrayOutputStream()

    private var peerWindow = 0

    private var pendingSegment: TcpSegment? = null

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
            windowSize = receiveWindow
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

        peerWindow = segment.windowSize

        rcvNxt = segment.sequenceNumber + 1u

        val response = TcpSegment(
            sequenceNumber = sndNxt,
            acknowledgmentNumber = rcvNxt,
            syn = true,
            ack = true,
            windowSize = receiveWindow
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

        peerWindow = segment.windowSize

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
        timeoutEvent?.let {
            engine.cancel(it)
        }

        timeoutEvent = null
        pendingSegment = null
        retransmissionCount = 0
        currentRto = initialRto
    }

    private fun handleTimeout() {
        timeoutEvent = null

        val segment = pendingSegment ?: return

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
        timeoutEvent = engine.schedule(currentRto) {
            handleTimeout()
        }
    }

    private fun sendReliably(segment: TcpSegment) {
        check(pendingSegment == null)

        pendingSegment = segment

        send(segment)
        scheduleTimeout()
    }

    private fun handleEstablished(segment: TcpSegment) {

        if (segment.rst || segment.fin || !segment.ack) {
            return
        }

        // Повторный SYN + ACK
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

        // Обработка пользовательских данных
        if (segment.payloadSize > 0) {
            handleData(segment)
        }
    }

    private fun handleAcknowledgment(segment: TcpSegment) {
        if (
            pendingSegment != null &&
            segment.acknowledgmentNumber == sndNxt
        ) {
            sndUna = segment.acknowledgmentNumber

            clearRetransmission()
        }
    }

    private fun handleData(segment: TcpSegment) {

        if (
            segment.sequenceNumber == rcvNxt &&
            segment.payloadSize <= receiveWindow
        ) {
            receivedData.write(segment.payload)

            rcvNxt += segment.payloadSize.toUInt()
        }

        sendAck()
    }


    fun getReceivedData(): ByteArray {
        return receivedData.toByteArray()
    }

    fun sendData(data: ByteArray): Int {
        check(state == TcpState.ESTABLISHED)

        if (pendingSegment != null) return 0

        val acceptedBytes = minOf(
            data.size,
            peerWindow
        )

        if (acceptedBytes == 0) return 0

        val segment = TcpSegment(
            sequenceNumber = sndNxt,
            acknowledgmentNumber = rcvNxt,
            ack = true,
            windowSize = receiveWindow,
            payload = data.copyOf(acceptedBytes)
        )

        sndNxt += segment.sequenceLength

        sendReliably(segment)

        return acceptedBytes
    }

    private fun sendAck() {
        send(
            TcpSegment(
                sequenceNumber = sndNxt,
                acknowledgmentNumber = rcvNxt,
                ack = true,
                windowSize = receiveWindow
            )
        )
    }
}
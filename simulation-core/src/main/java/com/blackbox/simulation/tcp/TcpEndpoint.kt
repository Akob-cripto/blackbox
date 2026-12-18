package com.blackbox.simulation.tcp

import com.blackbox.simulation.network.NetworkEndpoint
import com.blackbox.simulation.network.VirtualNetwork

class TcpEndpoint(
    private val network: VirtualNetwork<TcpSegment>,
    private val initialSequenceNumber: UInt,
    private val receiveWindow: Int = 4096
) : NetworkEndpoint<TcpSegment> {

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

        send(segment)
    }

    override fun receive(data: TcpSegment) {
        when (state) {
            TcpState.LISTEN -> handleListen(data)
            TcpState.SYN_SENT -> handleSynSent(data)
            TcpState.SYN_RECEIVED -> handleSynReceived(data)
            TcpState.ESTABLISHED -> Unit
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
            windowSize = receiveWindow
        )

        sndNxt += response.sequenceLength
        state = TcpState.SYN_RECEIVED

        send(response)
    }

    private fun handleSynSent(segment: TcpSegment) {
        if (!segment.syn || !segment.ack ||
            segment.rst || segment.fin ||
            segment.payloadSize != 0
        ) return

        if (segment.acknowledgmentNumber != sndNxt) return

        sndUna = segment.acknowledgmentNumber
        rcvNxt = segment.sequenceNumber + 1u

        state = TcpState.ESTABLISHED

        send(
            TcpSegment(
                sequenceNumber = sndNxt,
                acknowledgmentNumber = rcvNxt,
                ack = true,
                windowSize = receiveWindow
            )
        )
    }

    private fun handleSynReceived(segment: TcpSegment) {
        if (!segment.ack || segment.syn ||
            segment.rst || segment.fin ||
            segment.payloadSize != 0
        ) return

        if (segment.acknowledgmentNumber != sndNxt) return
        if (segment.sequenceNumber != rcvNxt) return

        sndUna = segment.acknowledgmentNumber
        state = TcpState.ESTABLISHED
    }

    private fun send(segment: TcpSegment) {
        network.send(peer, segment)
    }
}
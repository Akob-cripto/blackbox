package com.blackbox.simulation.controller

import com.blackbox.simulation.network.NetworkConfig
import com.blackbox.simulation.tcp.TcpEndpoint
import com.blackbox.simulation.tcp.TcpState

enum class Side {
    CLIENT,
    SERVER
}

class SimulationController(
    private val initialConfig: NetworkConfig = NetworkConfig(),
    private val seed: Long = 0L
) {
    private var session = SimulationSession(
        initialConfig,
        seed
    )

    val nextEventTime: Long?
        get() = session.engine.nextEventTime

    private var started = false

    fun connect() {
        check(!started) {
            "Call reset() before starting another connection"
        }

        started = true

        session.server.listen(session.client)
        session.client.connect(session.server)
    }

    fun step(): Boolean {
        return session.engine.step()
    }

    fun run() {
        session.engine.run()
    }

    fun hasEvents(): Boolean {
        return session.engine.hasEvents()
    }

    fun reset() {
        session = SimulationSession(initialConfig, seed)

        started = false
    }

    fun updateNetworkSettings(config: NetworkConfig) {
        session.network.updateConfig(config)
    }

    fun sendData(from: Side, data: ByteArray): Int {
        val sender = endpoint(from)

        check(sender.state == TcpState.ESTABLISHED) {
            "Sender is not connected"
        }

        return sender.sendData(data)
    }

    fun readData(at: Side, maxBytes: Int): ByteArray {
        require(maxBytes >= 0)

        return endpoint(at).readData(maxBytes)
    }

    fun peekData(at: Side): ByteArray {
        return endpoint(at).getReceivedData()
    }

    fun getLogs() = session.logger.getLogs().toList()

    fun getSnapshot(): SimulationSnapshot {
        return SimulationSnapshot(
            currentTime = session.engine.currentTime,
            hasEvents = hasEvents(),
            client = session.client.toSnapshot(),
            server = session.server.toSnapshot()
        )
    }

    private fun endpoint(side: Side): TcpEndpoint {
        return when (side) {
            Side.CLIENT -> session.client
            Side.SERVER -> session.server
        }
    }

    private fun TcpEndpoint.toSnapshot(): TcpEndpointSnapshot {
        return TcpEndpointSnapshot(
            state = state,
            sndUna = sndUna,
            sndNxt = sndNxt,
            rcvNxt = rcvNxt,
            sendBufferSize = sendBufferSize,
            receiveBufferSize = receiveBufferSize,
            reassemblyBufferSize = reassemblyBufferSize,
            receiveMemoryUsed = receiveMemoryUsed,
            unacknowledgedSegmentCount = unacknowledgedSegmentCount
        )
    }
}
package com.blackbox.simulation.controller

import com.blackbox.simulation.tcp.TcpState

data class SimulationSnapshot(
    val currentTime: Long,
    val hasEvents: Boolean,
    val client: TcpEndpointSnapshot,
    val server: TcpEndpointSnapshot
) {
    val connected: Boolean
        get() = client.state == TcpState.ESTABLISHED &&
                server.state == TcpState.ESTABLISHED
}
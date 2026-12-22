package com.blackbox.simulation.controller

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.logging.SimulationLogger
import com.blackbox.simulation.network.NetworkConfig
import com.blackbox.simulation.network.VirtualNetwork
import com.blackbox.simulation.tcp.TcpEndpoint
import com.blackbox.simulation.tcp.TcpSegment

internal class SimulationSession(
    config: NetworkConfig,
    seed: Long
) {
    val engine = SimulationEngine()

    val logger = SimulationLogger(engine)

    val network = VirtualNetwork<TcpSegment>(
        engine, config, seed, logger
    )

    val client = TcpEndpoint(
        engine,
        network,
        initialSequenceNumber = 1000u
    )

    val server = TcpEndpoint(
        engine,
        network,
        initialSequenceNumber = 5000u
    )
}
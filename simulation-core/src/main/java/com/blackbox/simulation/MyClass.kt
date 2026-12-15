package com.blackbox.simulation

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.network.NetworkConfig
import com.blackbox.simulation.network.NetworkEndpoint
import com.blackbox.simulation.network.VirtualNetwork

fun main() {
    val engine = SimulationEngine()

    val network = VirtualNetwork<String>(
        engine = engine,
        config = NetworkConfig(
            delay = 100,
            maxExtraDelay = 400
        ),
        seed = 42L
    )

    val server = object : NetworkEndpoint<String> {
        override fun receive(data: String) {
            println("${engine.currentTime} ms: Received $data")
        }
    }

    repeat(10) { i ->
        println("${engine.currentTime} ms: Sending Packet $i")

        network.send(server, "Packet $i")
    }

    engine.run()
}
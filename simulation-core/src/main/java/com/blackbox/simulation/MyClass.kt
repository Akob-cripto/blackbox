package com.blackbox.simulation

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.logging.SimulationLogger
import com.blackbox.simulation.network.*

fun main() {

    val engine = SimulationEngine()
    val logger = SimulationLogger(engine)

    val network = VirtualNetwork<String>(
        engine = engine,
        config = NetworkConfig(
            delay = 100,
            duplicationProbability = 1.0,
            duplicationDelay = 50
        ),
        seed = 42L,
        logger = logger
    )

    val server = object : NetworkEndpoint<String> {
        override fun receive(data: String) {
            // Пока ничего не делаем
        }
    }

    network.send(server, "Hello")

    network.updateConfig(
        NetworkConfig(lossProbability = 1.0)
    )

    network.send(server, "World")

    engine.run()

    logger.getLogs().forEach { entry ->
        println(
            "${entry.timestamp} ms | " +
                    "${entry.type} | " +
                    "Packet ${entry.packetId} | " +
                    "Duplicate: ${entry.isDuplicate}"
        )
    }


}
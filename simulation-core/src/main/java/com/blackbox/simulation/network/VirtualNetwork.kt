package com.blackbox.simulation.network

import com.blackbox.simulation.engine.SimulationEngine
import kotlin.random.Random

class VirtualNetwork<T>(
    private val engine: SimulationEngine,
    private var config: NetworkConfig = NetworkConfig(),
    seed: Long = 0L
) {

    private val random = Random(seed)

    fun send(
        receiver: NetworkEndpoint<T>,
        data: T
    ) {
        if (random.nextDouble() < config.lossProbability) {
            return
        }

        engine.schedule(config.delay) {
            receiver.receive(data)
        }
    }

    fun updateConfig(config: NetworkConfig) {
        this.config = config
    }
}
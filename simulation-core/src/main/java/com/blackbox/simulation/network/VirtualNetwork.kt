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
        val settings = config

        if (random.nextDouble() < settings.lossProbability) {
            return
        }

        engine.schedule(settings.delay) {
            receiver.receive(data)
        }

        if (random.nextDouble() < settings.duplicationProbability) {
            engine.schedule(
                Math.addExact(
                    settings.delay,
                    settings.duplicationDelay
                )
            ) {
                receiver.receive(data)
            }
        }
    }

    fun updateConfig(config: NetworkConfig) {
        this.config = config
    }
}
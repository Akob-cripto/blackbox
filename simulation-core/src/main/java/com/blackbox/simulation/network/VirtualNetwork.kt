package com.blackbox.simulation.network

import com.blackbox.simulation.engine.SimulationEngine
import kotlin.random.Random

class VirtualNetwork<T>(
    private val engine: SimulationEngine,
    private var config: NetworkConfig = NetworkConfig(),
    seed: Long = 0L
) {
    private val random = Random(seed)

    private fun calculateDelay(settings: NetworkConfig): Long {
        if (settings.maxExtraDelay == 0L) {
            return settings.delay
        }

        val extraDelay = random.nextLong(
            0L,
            settings.maxExtraDelay + 1
        )

        return Math.addExact(settings.delay, extraDelay)
    }

    fun send(
        receiver: NetworkEndpoint<T>,
        data: T
    ) {
        val settings = config

        if (random.nextDouble() < settings.lossProbability) {
            return
        }

        val deliveryDelay = calculateDelay(settings)

        engine.schedule(deliveryDelay) {
            receiver.receive(data)
        }

        if (random.nextDouble() < settings.duplicationProbability) {
            engine.schedule(
                Math.addExact(
                    deliveryDelay,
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
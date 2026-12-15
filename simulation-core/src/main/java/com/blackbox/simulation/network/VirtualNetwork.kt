package com.blackbox.simulation.network

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.logging.EventType
import com.blackbox.simulation.logging.SimulationLogger
import kotlin.random.Random

class VirtualNetwork<T>(
    private val engine: SimulationEngine,
    private var config: NetworkConfig = NetworkConfig(),
    seed: Long = 0L,
    private val logger: SimulationLogger
) {

    private val random = Random(seed)

    private var nextPacketId = 0L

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
        val packetId = nextPacketId++

        logger.log(
            type = EventType.SENT,
            message = "Packet sent",
            packetId = packetId
        )

        if (random.nextDouble() < settings.lossProbability) {

            logger.log(
                type = EventType.DROPPED,
                message = "Packet dropped",
                packetId = packetId
            )

            return
        }

        val deliveryDelay = calculateDelay(settings)

        scheduleDelivery(
            receiver = receiver,
            data = data,
            packetId = packetId,
            delay = deliveryDelay
        )

        if (random.nextDouble() < settings.duplicationProbability) {

            val duplicateDelay = Math.addExact(
                deliveryDelay,
                settings.duplicationDelay
            )

            scheduleDelivery(
                receiver = receiver,
                data = data,
                packetId = packetId,
                delay = duplicateDelay,
                isDuplicate = true
            )

            logger.log(
                type = EventType.DUPLICATED,
                message = "Duplicate scheduled",
                packetId = packetId,
                isDuplicate = true
            )
        }
    }

    private fun scheduleDelivery(
        receiver: NetworkEndpoint<T>,
        data: T,
        packetId: Long,
        delay: Long,
        isDuplicate: Boolean = false
    ) {
        engine.schedule(delay) {

            logger.log(
                type = EventType.DELIVERED,
                message = "Packet delivered",
                packetId = packetId,
                isDuplicate = isDuplicate
            )

            receiver.receive(data)
        }
    }

    fun updateConfig(config: NetworkConfig) {
        this.config = config
    }
}
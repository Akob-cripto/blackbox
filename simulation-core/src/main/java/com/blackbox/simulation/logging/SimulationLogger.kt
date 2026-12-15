package com.blackbox.simulation.logging

import com.blackbox.simulation.engine.SimulationEngine

class SimulationLogger(
    private val engine: SimulationEngine,
    private val maxEntries: Int = 10_000
) {

    private val logs = mutableListOf<LogEntry>()

    init {
        require(maxEntries > 0)
    }

    fun log(
        type: EventType,
        message: String,
        packetId: Long? = null,
        isDuplicate: Boolean = false
    ) {
        check(logs.size < maxEntries) {
            "Simulation log limit reached"
        }

        val entry = LogEntry(
            timestamp = engine.currentTime,
            type = type,
            message = message,
            packetId = packetId,
            isDuplicate = isDuplicate
        )

        logs.add(entry)
    }

    fun getLogs(): List<LogEntry> {
        return logs.toList()
    }

    fun size(): Int {
        return logs.size
    }

    fun clear() {
        logs.clear()
    }
}
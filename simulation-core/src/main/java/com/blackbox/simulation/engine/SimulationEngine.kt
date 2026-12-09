package com.blackbox.simulation.engine

class SimulationEngine {

    private val clock = VirtualClock()
    private val eventQueue = EventQueue()

    private var nextEventId = 0L

    val currentTime: Long
        get() = clock.currentTime

    fun schedule(delay: Long, action: () -> Unit) {
        require(delay >= 0) {
            "Delay cannot be negative"
        }

        val event = SimulationEvent(
            id = nextEventId++,
            scheduledTime = Math.addExact(currentTime, delay),
            action = action
        )

        eventQueue.add(event)
    }

    fun step(): Boolean {
        val event = eventQueue.poll() ?: return false

        clock.advanceTo(event.scheduledTime)

        event.action()

        return true
    }

    fun run() {
        while (step()) {
            // Execute events until the queue is empty
        }
    }

    fun hasEvents(): Boolean {
        return !eventQueue.isEmpty()
    }

    fun reset() {
        eventQueue.clear()
        clock.reset()
        nextEventId = 0L
    }
}
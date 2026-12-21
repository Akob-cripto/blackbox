package com.blackbox.simulation.engine

import java.util.PriorityQueue

class EventQueue {

    private val queue = PriorityQueue<SimulationEvent>(
        compareBy<SimulationEvent> { it.scheduledTime }
            .thenBy { it.id }
    )

    fun add(event: SimulationEvent) {
        queue.add(event)
    }

    fun poll(): SimulationEvent? {
        return queue.poll()
    }

    fun peek(): SimulationEvent? {
        return queue.peek()
    }

    fun isEmpty(): Boolean {
        return queue.isEmpty()
    }

    fun clear() {
        queue.clear()
    }

    fun size(): Int {
        return queue.size
    }

    fun remove(event: SimulationEvent): Boolean {
        return queue.removeIf { it === event }
    }
}
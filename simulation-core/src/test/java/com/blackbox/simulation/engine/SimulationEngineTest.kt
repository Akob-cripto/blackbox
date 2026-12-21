package com.blackbox.simulation.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulationEngineTest {

    @Test
    fun `event is executed at scheduled time`() {
        val engine = SimulationEngine()
        var executionTime = -1L

        engine.schedule(100L) {
            executionTime = engine.currentTime
        }

        engine.step()

        assertEquals(100L, executionTime)
    }

    @Test
    fun `events execute in chronological order`() {
        val engine = SimulationEngine()
        val result = mutableListOf<Int>()

        engine.schedule(300L) { result.add(3) }
        engine.schedule(100L) { result.add(1) }
        engine.schedule(200L) { result.add(2) }

        engine.run()

        assertEquals(listOf(1, 2, 3), result)
    }

    @Test
    fun `events with equal time execute in insertion order`() {
        val engine = SimulationEngine()
        val result = mutableListOf<Int>()

        engine.schedule(100L) { result.add(1) }
        engine.schedule(100L) { result.add(2) }
        engine.schedule(100L) { result.add(3) }

        engine.run()

        assertEquals(listOf(1, 2, 3), result)
    }

    @Test
    fun `step returns false when queue is empty`() {
        val engine = SimulationEngine()

        assertFalse(engine.step())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative delay is rejected`() {
        val engine = SimulationEngine()

        engine.schedule(-100L) {}
    }

    @Test
    fun `reset clears events and virtual time`() {
        val engine = SimulationEngine()

        engine.schedule(100L) {}
        engine.schedule(200L) {}

        engine.step()
        engine.reset()

        assertEquals(0L, engine.currentTime)
        assertFalse(engine.hasEvents())
    }

    @Test
    fun `run executes all scheduled events`() {
        val engine = SimulationEngine()
        var counter = 0

        repeat(10) {
            engine.schedule(it * 100L) {
                counter++
            }
        }

        engine.run()

        assertEquals(10, counter)
        assertEquals(900L, engine.currentTime)
        assertFalse(engine.hasEvents())
    }

    @Test
    fun `cancelled event is not executed`() {
        val engine = SimulationEngine()
        var executed = false

        val event = engine.schedule(1000L) {
            executed = true
        }

        assertTrue(engine.cancel(event))

        engine.run()

        assertFalse(executed)
        assertFalse(engine.hasEvents())
        assertEquals(0L, engine.currentTime)
    }
}
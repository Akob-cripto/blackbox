package com.blackbox.simulation.controller

import com.blackbox.simulation.network.NetworkConfig
import org.junit.Assert.*
import org.junit.Test

class SimulationControllerTest {

    @Test
    fun `controller establishes connection`() {
        val controller = SimulationController(
            NetworkConfig(delay = 100L)
        )

        controller.connect()
        controller.run()

        val snapshot = controller.getSnapshot()

        assertTrue(snapshot.connected)
        assertEquals(300L, snapshot.currentTime)
        assertFalse(snapshot.hasEvents)
    }
}
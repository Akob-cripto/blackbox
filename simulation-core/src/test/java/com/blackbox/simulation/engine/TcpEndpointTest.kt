package com.blackbox.simulation.tcp

import com.blackbox.simulation.engine.SimulationEngine
import com.blackbox.simulation.logging.SimulationLogger
import com.blackbox.simulation.network.NetworkConfig
import com.blackbox.simulation.network.VirtualNetwork
import org.junit.Assert.*
import org.junit.Test

class TcpEndpointTest {

    @Test
    fun `three way handshake establishes connection`() {
        val engine = SimulationEngine()
        val logger = SimulationLogger(engine)

        val network = VirtualNetwork<TcpSegment>(
            engine = engine,
            config = NetworkConfig(delay = 100L),
            logger = logger
        )

        val client = TcpEndpoint(network, 100u)
        val server = TcpEndpoint(network, 500u)

        server.listen(client)
        client.connect(server)

        assertEquals(TcpState.SYN_SENT, client.state)
        assertEquals(TcpState.LISTEN, server.state)

        engine.step()

        assertEquals(TcpState.SYN_RECEIVED, server.state)
        assertEquals(100L, engine.currentTime)

        engine.step()

        assertEquals(TcpState.ESTABLISHED, client.state)
        assertEquals(200L, engine.currentTime)

        engine.step()

        assertEquals(TcpState.ESTABLISHED, server.state)
        assertEquals(300L, engine.currentTime)

        assertEquals(101u, client.sndUna)
        assertEquals(501u, server.sndUna)

        assertEquals(501u, client.rcvNxt)
        assertEquals(101u, server.rcvNxt)

        assertFalse(engine.hasEvents())
    }
}
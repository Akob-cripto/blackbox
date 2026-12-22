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

        val client = TcpEndpoint(engine, network, 100u)
        val server = TcpEndpoint(engine, network, 500u)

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

        println("Client state: ${client.state}")
        println("Server state: ${server.state}")
        println("Time: ${engine.currentTime}")

        logger.getLogs().forEach {
            println(it)
        }

        assertEquals(TcpState.ESTABLISHED, server.state)
        assertEquals(300L, engine.currentTime)

        assertEquals(101u, client.sndUna)
        assertEquals(501u, server.sndUna)

        assertEquals(501u, client.rcvNxt)
        assertEquals(101u, server.rcvNxt)

        assertFalse(engine.hasEvents())
    }

    @Test
    fun `connection is established after SYN loss`() {
        val engine = SimulationEngine()
        val logger = SimulationLogger(engine)

        val network = VirtualNetwork<TcpSegment>(
            engine = engine,
            config = NetworkConfig(
                delay = 100L,
                lossProbability = 1.0
            ),
            logger = logger
        )

        val client = TcpEndpoint(engine, network, 100u)
        val server = TcpEndpoint(engine, network, 500u)

        server.listen(client)
        client.connect(server)

        // Первый SYN гарантированно потерян.

        assertEquals(TcpState.SYN_SENT, client.state)
        assertEquals(TcpState.LISTEN, server.state)

        network.updateConfig(
            NetworkConfig(
                delay = 100L,
                lossProbability = 0.0
            )
        )

        engine.run()

        assertEquals(TcpState.ESTABLISHED, client.state)
        assertEquals(TcpState.ESTABLISHED, server.state)

        assertEquals(1300L, engine.currentTime)
        assertFalse(engine.hasEvents())
    }

    @Test
    fun `connection is established after SYN ACK loss`() {
        val engine = SimulationEngine()
        val logger = SimulationLogger(engine)

        val network = VirtualNetwork<TcpSegment>(
            engine = engine,
            config = NetworkConfig(delay = 100L),
            logger = logger
        )

        val client = TcpEndpoint(engine, network, 100u)
        val server = TcpEndpoint(engine, network, 500u)

        server.listen(client)
        client.connect(server)

        // SYN уже отправлен.
        // Следующий отправленный сегмент будет потерян.
        network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        engine.step()

        assertEquals(TcpState.SYN_RECEIVED, server.state)
        assertEquals(TcpState.SYN_SENT, client.state)

        network.updateConfig(NetworkConfig())

        engine.run()

        assertEquals(TcpState.ESTABLISHED, client.state)
        assertEquals(TcpState.ESTABLISHED, server.state)
        assertFalse(engine.hasEvents())
    }

    @Test
    fun `connection is established after final ACK loss`() {
        val engine = SimulationEngine()
        val logger = SimulationLogger(engine)

        val network = VirtualNetwork<TcpSegment>(
            engine = engine,
            config = NetworkConfig(delay = 100L),
            logger = logger
        )

        val client = TcpEndpoint(engine, network, 100u)
        val server = TcpEndpoint(engine, network, 500u)

        server.listen(client)
        client.connect(server)

        engine.step()

        // SYN + ACK уже отправлен.
        // Финальный ACK будет потерян.
        network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        engine.step()

        assertEquals(TcpState.ESTABLISHED, client.state)
        assertEquals(TcpState.SYN_RECEIVED, server.state)

        network.updateConfig(NetworkConfig())

        engine.run()

        assertEquals(TcpState.ESTABLISHED, client.state)
        assertEquals(TcpState.ESTABLISHED, server.state)
        assertFalse(engine.hasEvents())
    }

    @Test
    fun `connection closes after retransmission limit`() {
        val engine = SimulationEngine()
        val logger = SimulationLogger(engine)

        val network = VirtualNetwork<TcpSegment>(
            engine = engine,
            config = NetworkConfig(lossProbability = 1.0),
            logger = logger
        )

        val client = TcpEndpoint(
            engine = engine,
            network = network,
            initialSequenceNumber = 100u,
            initialRto = 1000L,
            maxRetransmissions = 2
        )

        val server = TcpEndpoint(engine, network, 500u)

        server.listen(client)
        client.connect(server)

        engine.step()

        assertEquals(1000L, engine.currentTime)
        assertEquals(TcpState.SYN_SENT, client.state)

        engine.step()

        assertEquals(3000L, engine.currentTime)
        assertEquals(TcpState.SYN_SENT, client.state)

        engine.step()

        assertEquals(7000L, engine.currentTime)
        assertEquals(TcpState.CLOSED, client.state)

        assertFalse(engine.hasEvents())
    }

    @Test
    fun `data is transmitted successfully`() {
        val pair = ConnectedPair()

        val data = "Hello".encodeToByteArray()

        assertEquals(5, pair.client.sendData(data))

        pair.engine.run()

        assertArrayEquals(data, pair.server.getReceivedData())

        assertEquals(106u, pair.client.sndNxt)
        assertEquals(106u, pair.client.sndUna)
        assertEquals(106u, pair.server.rcvNxt)

        assertFalse(pair.engine.hasEvents())
    }

    @Test
    fun `lost data segment is retransmitted`() {
        val pair = ConnectedPair()

        pair.network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        val data = "Hello".encodeToByteArray()

        pair.client.sendData(data)

        pair.network.updateConfig(NetworkConfig())

        pair.engine.run()

        assertArrayEquals(data, pair.server.getReceivedData())
        assertEquals(106u, pair.client.sndUna)
        assertEquals(1500L, pair.engine.currentTime)

        assertFalse(pair.engine.hasEvents())
    }

    @Test
    fun `lost ACK does not cause duplicate data`() {
        val pair = ConnectedPair()

        val data = "Hello".encodeToByteArray()

        pair.client.sendData(data)

        pair.network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        pair.engine.step()

        pair.network.updateConfig(NetworkConfig())

        pair.engine.run()

        assertArrayEquals(data, pair.server.getReceivedData())

        assertEquals(106u, pair.client.sndUna)
        assertEquals(106u, pair.server.rcvNxt)

        assertFalse(pair.engine.hasEvents())
    }

    @Test
    fun `buffered data is transmitted automatically`() {
        val pair = ConnectedPair()

        assertEquals(
            5,
            pair.client.sendData("Hello".encodeToByteArray())
        )

        assertEquals(
            5,
            pair.client.sendData("World".encodeToByteArray())
        )

        assertEquals(10, pair.client.sendBufferSize)

        pair.engine.run()

        assertEquals(
            "HelloWorld",
            pair.server.getReceivedData().decodeToString()
        )

        assertEquals(0, pair.client.sendBufferSize)
        assertEquals(10, pair.server.receiveBufferSize)
    }

    @Test
    fun `transmission resumes after receive buffer is read`() {
        val engine = SimulationEngine()
        val logger = SimulationLogger(engine)

        val network = VirtualNetwork<TcpSegment>(
            engine = engine,
            config = NetworkConfig(delay = 100L),
            logger = logger
        )

        val client = TcpEndpoint(engine, network, 100u)

        val server = TcpEndpoint(
            engine = engine,
            network = network,
            initialSequenceNumber = 500u,
            receiveWindow = 4
        )

        server.listen(client)
        client.connect(server)

        engine.run()

        client.sendData("HelloWorld".encodeToByteArray())

        engine.run()

        assertEquals(4, server.receiveBufferSize)
        assertEquals(6, client.sendBufferSize)

        assertEquals(
            "Hell",
            server.readData(4).decodeToString()
        )

        engine.run()

        assertEquals(
            "oWor",
            server.readData(4).decodeToString()
        )

        engine.run()

        assertEquals(
            "ld",
            server.getReceivedData().decodeToString()
        )

        assertEquals(0, client.sendBufferSize)
    }

    @Test
    fun `multiple segments are sent before acknowledgment`() {
        val pair = ConnectedPair(maxSegmentSize = 3)

        pair.client.sendData("HelloWorld".encodeToByteArray())

        assertEquals(4, pair.client.unacknowledgedSegmentCount)

        assertEquals(101u, pair.client.sndUna)
        assertEquals(111u, pair.client.sndNxt)

        assertEquals(10, pair.client.sendBufferSize)

        pair.engine.run()

        assertEquals(
            "HelloWorld",
            pair.server.getReceivedData().decodeToString()
        )

        assertEquals(0, pair.client.unacknowledgedSegmentCount)
        assertEquals(0, pair.client.sendBufferSize)
        assertEquals(111u, pair.client.sndUna)

        assertEquals(500L, pair.engine.currentTime)

        assertFalse(pair.engine.hasEvents())
    }

    @Test
    fun `cumulative ACK recovers from earlier ACK loss`() {
        val pair = ConnectedPair(maxSegmentSize = 3)

        pair.client.sendData("HelloWorld".encodeToByteArray())

        pair.network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        // Доставляется первый сегмент,
        // но его ACK теряется.
        pair.engine.step()

        pair.network.updateConfig(NetworkConfig())

        pair.engine.run()

        assertEquals(
            "HelloWorld",
            pair.server.getReceivedData().decodeToString()
        )

        assertEquals(111u, pair.client.sndUna)
        assertEquals(0, pair.client.sendBufferSize)
        assertEquals(0, pair.client.unacknowledgedSegmentCount)

        // Повторная передача не потребовалась.
        assertEquals(500L, pair.engine.currentTime)
    }

    @Test
    fun `oldest lost segment is retransmitted`() {
        val pair = ConnectedPair(maxSegmentSize = 3)

        pair.network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        pair.client.sendData("abc".encodeToByteArray())

        pair.network.updateConfig(NetworkConfig())

        pair.client.sendData("def".encodeToByteArray())

        assertEquals(2, pair.client.unacknowledgedSegmentCount)

        pair.engine.run()

        assertEquals(
            "abcdef",
            pair.server.getReceivedData().decodeToString()
        )

        assertEquals(0, pair.client.sendBufferSize)
        assertEquals(0, pair.client.unacknowledgedSegmentCount)

        assertFalse(pair.engine.hasEvents())
    }

    @Test
    fun `receiver reassembles out of order segments`() {
        val pair = ConnectedPair(maxSegmentSize = 3)

        pair.network.updateConfig(
            NetworkConfig(lossProbability = 1.0)
        )

        pair.client.sendData("ABC".encodeToByteArray())

        pair.network.updateConfig(NetworkConfig())

        pair.client.sendData("DEF".encodeToByteArray())

        // DEF доставляется раньше ABC.
        pair.engine.step()

        assertEquals(3, pair.server.reassemblyBufferSize)
        assertEquals(0, pair.server.receiveBufferSize)
        assertEquals(101u, pair.server.rcvNxt)

        pair.engine.run()

        assertEquals(
            "ABCDEF",
            pair.server.getReceivedData().decodeToString()
        )

        assertEquals(0, pair.server.reassemblyBufferSize)
        assertEquals(6, pair.server.receiveBufferSize)
        assertEquals(0, pair.client.unacknowledgedSegmentCount)
        assertEquals(107u, pair.client.sndUna)

        assertEquals(1500L, pair.engine.currentTime)

        assertFalse(pair.engine.hasEvents())
    }
}

private class ConnectedPair(
    maxSegmentSize: Int = 1024
)  {
    val engine = SimulationEngine()
    val logger = SimulationLogger(engine)

    val network = VirtualNetwork<TcpSegment>(
        engine = engine,
        config = NetworkConfig(delay = 100L),
        logger = logger
    )

    val client = TcpEndpoint(
        engine = engine,
        network = network,
        initialSequenceNumber = 100u,
        maxSegmentSize = maxSegmentSize
    )
    val server = TcpEndpoint(engine, network, 500u)

    init {
        server.listen(client)
        client.connect(server)

        engine.run()
    }
}
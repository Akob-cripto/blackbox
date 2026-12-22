package com.blackbox.simulation.controller

import com.blackbox.simulation.tcp.TcpState

data class TcpEndpointSnapshot(
    val state: TcpState,
    val sndUna: UInt,
    val sndNxt: UInt,
    val rcvNxt: UInt,
    val sendBufferSize: Int,
    val receiveBufferSize: Int,
    val reassemblyBufferSize: Int,
    val receiveMemoryUsed: Int,
    val unacknowledgedSegmentCount: Int
)
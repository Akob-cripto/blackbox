package com.blackbox.simulation.engine

data class SimulationEvent(
    val id: Long,
    val scheduledTime: Long,
    val action: () -> Unit
)
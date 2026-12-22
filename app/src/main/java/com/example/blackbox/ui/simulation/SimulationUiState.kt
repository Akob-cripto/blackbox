package com.example.blackbox.ui.simulation

import com.blackbox.simulation.controller.SimulationSnapshot

data class SimulationUiState(
    val snapshot: SimulationSnapshot,
    val isPlaying: Boolean = false,
    val speed: Double = 1.0,
    val errorMessage: String? = null
)
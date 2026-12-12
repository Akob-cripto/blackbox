package com.blackbox.simulation.network

data class NetworkConfig(
    val delay: Long = 100L,
    val lossProbability: Double = 0.0
) {
    init {
        require(delay >= 0) {
            "Network delay cannot be negative"
        }

        require(lossProbability in 0.0..1.0) {
            "Loss probability must be between 0 and 1"
        }
    }
}
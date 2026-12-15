package com.blackbox.simulation.network

data class NetworkConfig(
    val delay: Long = 100L,
    val lossProbability: Double = 0.0,
    val duplicationProbability: Double = 0.0,
    val duplicationDelay: Long = 50L
) {
    init {
        require(delay >= 0)
        require(lossProbability in 0.0..1.0)
        require(duplicationProbability in 0.0..1.0)
        require(duplicationDelay >= 0)
    }
}
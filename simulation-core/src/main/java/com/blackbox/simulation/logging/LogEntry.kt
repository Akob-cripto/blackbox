package com.blackbox.simulation.logging

data class LogEntry(
    val timestamp: Long,
    val type: EventType,
    val message: String,
    val packetId: Long? = null,
    val isDuplicate: Boolean = false
)
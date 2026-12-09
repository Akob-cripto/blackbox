package com.blackbox.simulation.engine

class VirtualClock {

    var currentTime: Long = 0L
        private set

    fun advanceTo(time: Long) {
        require(time >= currentTime) {
            "Cannot move virtual time backwards"
        }

        currentTime = time
    }

    fun reset() {
        currentTime = 0L
    }
}
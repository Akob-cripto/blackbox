package com.blackbox.simulation.network

interface NetworkEndpoint<T> {

    fun receive(data: T)
}
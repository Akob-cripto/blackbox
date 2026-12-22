package com.example.blackbox.ui.simulation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blackbox.simulation.controller.SimulationController
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class SimulationViewModel : ViewModel() {

    private val controller = SimulationController()

    private val _uiState = MutableStateFlow(
        SimulationUiState(
            snapshot = controller.getSnapshot()
        )
    )

    val uiState = _uiState.asStateFlow()

    private var playbackJob: Job? = null

    fun connect() {
        if (_uiState.value.isPlaying) return

        try {
            controller.connect()
            publishState()
        } catch (e: IllegalStateException) {
            _uiState.update {
                it.copy(errorMessage = e.message)
            }
        }
    }

    fun step() {
        if (_uiState.value.isPlaying) return

        controller.step()

        publishState()
    }

    fun pause() {
        val job = playbackJob

        playbackJob = null
        job?.cancel()

        publishState(isPlaying = false)
    }

    fun reset() {
        pause()

        controller.reset()

        _uiState.value = SimulationUiState(
            snapshot = controller.getSnapshot(),
            speed = _uiState.value.speed
        )
    }

    private fun publishState(
        isPlaying: Boolean = _uiState.value.isPlaying
    ) {
        _uiState.update {
            it.copy(
                snapshot = controller.getSnapshot(),
                isPlaying = isPlaying
            )
        }
    }

    fun play() {

        if (playbackJob != null) return
        if (!controller.hasEvents()) return

        val job = viewModelScope.launch(
            start = CoroutineStart.LAZY
        ) {
            try {
                while (isActive) {

                    val nextTime =
                        controller.nextEventTime ?: break

                    val currentTime =
                        controller.getSnapshot().currentTime

                    val virtualDelay =
                        nextTime - currentTime

                    val realDelay =
                        (virtualDelay / _uiState.value.speed)
                            .toLong()

                    delay(realDelay)

                    ensureActive()

                    controller.step()

                    publishState()

                    yield()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = e.message)
                }
            } finally {
                if (playbackJob === coroutineContext[Job]) {
                    playbackJob = null

                    publishState(isPlaying = false)
                }
            }
        }

        playbackJob = job

        publishState(isPlaying = true)

        job.start()
    }

    fun setSpeed(speed: Double) {
        require(speed in setOf(0.5, 1.0, 2.0, 4.0))

        val wasPlaying = _uiState.value.isPlaying

        if (wasPlaying) pause()

        _uiState.update {
            it.copy(speed = speed)
        }

        if (wasPlaying) play()
    }
}
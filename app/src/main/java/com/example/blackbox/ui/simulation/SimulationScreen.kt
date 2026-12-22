package com.example.blackbox.ui.simulation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blackbox.simulation.controller.TcpEndpointSnapshot
import com.blackbox.simulation.tcp.TcpState

@Composable
fun SimulationScreen(
    viewModel: SimulationViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot = uiState.snapshot

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.pause()
    }

    val canConnect = !uiState.isPlaying &&
            snapshot.currentTime == 0L &&
            !snapshot.hasEvents &&
            snapshot.client.state == TcpState.CLOSED &&
            snapshot.server.state == TcpState.CLOSED

    val connectionStatus = when {
        snapshot.connected -> "Connected"
        canConnect -> "Not connected"
        snapshot.hasEvents && (
                snapshot.client.state == TcpState.SYN_SENT ||
                        snapshot.server.state == TcpState.SYN_RECEIVED
                ) -> "Handshake"
        else -> "Not connected"
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = "BlackBox",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "TCP Simulation",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Virtual time")
                    Text(
                        text = "${snapshot.currentTime} ms",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(connectionStatus)
                    Text(
                        text = if (uiState.isPlaying) "Playing" else "Paused",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EndpointCard(
                    title = "Client",
                    snapshot = snapshot.client,
                    modifier = Modifier.weight(1f)
                )
                EndpointCard(
                    title = "Server",
                    snapshot = snapshot.server,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = viewModel::connect,
                enabled = canConnect,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Connect")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (uiState.isPlaying) viewModel.pause()
                        else viewModel.play()
                    },
                    enabled = uiState.isPlaying || snapshot.hasEvents,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(if (uiState.isPlaying) "Pause" else "Play")
                }

                OutlinedButton(
                    onClick = viewModel::step,
                    enabled = !uiState.isPlaying && snapshot.hasEvents,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Step")
                }

                OutlinedButton(
                    onClick = viewModel::reset,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Reset")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Playback speed",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.5, 1.0, 2.0, 4.0).forEach { speed ->
                        FilterChip(
                            selected = uiState.speed == speed,
                            onClick = { viewModel.setSpeed(speed) },
                            label = {
                                Text(
                                    if (speed == 0.5) "0.5×"
                                    else "${speed.toInt()}×"
                                )
                            }
                        )
                    }
                }
            }

            uiState.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun EndpointCard(
    title: String,
    snapshot: TcpEndpointSnapshot,
    modifier: Modifier = Modifier
) {
    OutlinedCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = snapshot.state.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (snapshot.state == TcpState.ESTABLISHED) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontFamily = FontFamily.Monospace
            )

            HorizontalDivider()

            EndpointMetric("SND.UNA", snapshot.sndUna.toString())
            EndpointMetric("SND.NXT", snapshot.sndNxt.toString())
            EndpointMetric("RCV.NXT", snapshot.rcvNxt.toString())

            HorizontalDivider()

            EndpointMetric("Send buffer", "${snapshot.sendBufferSize} B")
            EndpointMetric("Receive buffer", "${snapshot.receiveBufferSize} B")
            EndpointMetric("Reassembly", "${snapshot.reassemblyBufferSize} B")
            EndpointMetric("Receive memory", "${snapshot.receiveMemoryUsed} B")
            EndpointMetric(
                "Unacknowledged",
                snapshot.unacknowledgedSegmentCount.toString()
            )
        }
    }
}

@Composable
private fun EndpointMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace
        )
    }
}

# BlackBox

**An interactive TCP protocol simulator for Android.**

BlackBox helps computer networking students understand TCP by experimenting with a virtual client and server. Instead of observing real network traffic, users control a simulated connection and inspect how the protocol's internal state changes over time.

Kotlin · Jetpack Compose · Discrete-event simulation · JUnit

> **Project status:** actively in development. The simulation core and the first interactive Android screen are available. Packet visualization and experiment configuration are planned for upcoming iterations.

## Features

### Android application

- Establish a TCP connection between two virtual endpoints.
- Advance the simulation one event at a time or play it automatically.
- Pause, reset and adjust playback speed (0.5×, 1×, 2×, 4×).
- Inspect both endpoints' TCP states, sequence numbers and buffer usage.
- Observe virtual simulation time independently of wall-clock time.

### Simulation core

- Priority-based event queue and virtual clock.
- Independent client and server TCP state machines.
- Three-way handshake, acknowledgment processing and bidirectional byte-stream transfer.
- Send and receive buffers, retransmission tracking and out-of-order data reassembly.
- Configurable network delay, packet loss and duplication.
- Seeded network simulation for repeatable experiments given the same inputs.
- Controller API, state snapshots and event logging.

Network configuration, sending and reading application data, and the event log are available at the core API level; their interactive Android controls are not yet implemented.

## Example: TCP three-way handshake

With a fixed one-way delay of 100 ms and no packet loss, the user can step through the following connection establishment:

| Virtual time | Event | Client state | Server state |
| --- | --- | --- | --- |
| 0 ms | Start connection / send SYN | SYN_SENT | LISTEN |
| 100 ms | SYN arrives; server sends SYN-ACK | SYN_SENT | SYN_RECEIVED |
| 200 ms | SYN-ACK arrives; client sends ACK | ESTABLISHED | SYN_RECEIVED |
| 300 ms | ACK arrives | ESTABLISHED | ESTABLISHED |

The endpoints are simulated independently: the client can reach ESTABLISHED before the server does.

## Architecture

BlackBox separates the Android presentation layer from its simulation logic.

```mermaid
flowchart TD
    subgraph APP["app · Android"]
        UI["SimulationScreen"]
        VM["SimulationViewModel"]
        UI -->|"User actions"| VM
        VM -->|"UI state"| UI
    end
    subgraph CORE["simulation-core · Kotlin/JVM"]
        C["SimulationController"]
        E["SimulationEngine"]
        N["VirtualNetwork"]
        T["TCP endpoints"]
        L["SimulationLogger"]
        C --> E
        C --> N
        C --> T
        C --> L
        T --> N
        N --> T
        N -->|"Schedule delivery"| E
    end
    VM -->|"Commands"| C
    C -->|"State snapshots"| VM
```

| Module | Responsibility |
| --- | --- |
| `app` | Compose interface, playback controls and lifecycle-aware UI state |
| `simulation-core` | Virtual time, network behavior, TCP mechanisms, logging and experiment coordination |

The simulation core does not depend on Android, which makes the protocol logic reusable and independently testable on the JVM.

See [Architecture](docs/architecture.md) for additional details.

## Getting started

### Requirements

- Android Studio with the Android SDK required by the project's Gradle configuration.
- An Android emulator or physical device compatible with the project's minimum SDK.
- The Gradle wrapper included in the repository.

### Run locally

1. Clone the repository and open its root directory in Android Studio.
2. Allow Gradle synchronization to finish.
3. Select an emulator or Android device.
4. Run the `app` configuration.
5. Press **Connect**, then **Step** or **Play** to observe the connection.

To build a debug APK from the project root (Windows PowerShell):

```powershell
.\gradlew.bat :app:assembleDebug
```

On macOS or Linux:

```bash
./gradlew :app:assembleDebug
```

## Testing

The simulation core uses JVM unit tests to verify protocol behavior without requiring an Android device.

The controller test suite includes connection establishment, bidirectional data delivery, receive-buffer reads and window updates, reset behavior, and continuation of a large transfer when receiver memory becomes available.

Run the simulation core tests from the project root:

```powershell
.\gradlew.bat :simulation-core:test
```

On macOS or Linux:

```bash
./gradlew :simulation-core:test
```

## Roadmap

- [x] Discrete-event simulation engine
- [x] Virtual network and configurable delivery conditions
- [x] Core TCP handshake and data-transfer mechanisms
- [x] Simulation controller and state snapshots
- [x] Initial Android interface with step-by-step execution and playback
- [ ] Interactive packet timeline and segment inspection
- [ ] Experiment configuration, seed input and network parameters in the UI
- [ ] Application-level data sending and reading controls
- [ ] Event log and experiment history in the UI
- [ ] Additional TCP mechanisms and documented protocol conformance
- [ ] Persistent experiment configurations and guided learning scenarios

## Scope and limitations

BlackBox is an educational simulator, not a production TCP/IP implementation or a packet sniffer. It currently uses a fixed two-endpoint topology and a modeled virtual network; it does not send actual TCP packets over the Internet.

The TCP implementation is incremental. Supported mechanisms and simplifications should be documented and tested as the project develops. Full RFC conformance is not claimed.

## Technologies

- **Kotlin** — application and simulation logic
- **Jetpack Compose / Material 3** — Android UI
- **AndroidX ViewModel and StateFlow** — UI state management
- **Kotlin coroutines** — playback orchestration
- **Gradle** — multi-module build
- **JUnit** — simulation unit tests

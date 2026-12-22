# BlackBox: Architecture

## Design goals

- Allow students to inspect and control protocol behavior step by step.
- Keep the simulation independent of Android and real network connections.
- Reproduce experiments when the initial configuration, random seed and user actions are identical.
- Support additional protocol mechanisms without coupling them to the screen.
- Make protocol state and simulation time observable through stable data snapshots.

## Module boundaries

```text
BlackBox
├── app/
│   └── Android UI, UI state and playback orchestration
└── simulation-core/
    ├── engine/       Discrete-event execution and virtual time
    ├── network/      Virtual packet transport and delivery conditions
    ├── tcp/          TCP endpoints, segment handling and buffers
    ├── logging/      Simulation event log
    └── controller/   Experiment management and state snapshots
```

The dependency direction is `app → simulation-core`. The core contains no Android UI code.

## Component responsibilities

| Component | Responsibility |
| --- | --- |
| `SimulationEvent` | Represents an action scheduled for a virtual timestamp |
| `EventQueue` | Orders events by scheduled time and event ID |
| `VirtualClock` | Maintains the current virtual time |
| `SimulationEngine` | Schedules and processes events and advances the clock |
| `NetworkConfig` | Describes modeled delivery conditions |
| `VirtualNetwork` | Applies network conditions and schedules packet delivery |
| `TcpEndpoint` | Maintains each endpoint's independent TCP state and processes segments |
| `TcpBuffer` | Stores bytes for sending or receiving |
| `RetransmissionQueue` / `ReassemblyBuffer` | Represent retransmission tracking and out-of-order receive data |
| `SimulationLogger` | Records simulation activity with virtual timestamps |
| `SimulationController` | Exposes experiment operations and produces snapshots |
| `SimulationViewModel` | Publishes UI state and orchestrates playback |
| `SimulationScreen` | Displays snapshots and forwards user commands |

## Event execution model

The engine simulates time rather than waiting for real network activity. Events are ordered by virtual timestamp; event IDs provide a stable order when timestamps are equal.

For example, the sender asks the virtual network to deliver a segment. Network conditions determine whether the segment is lost or scheduled for delivery. When the delivery event executes, the receiving endpoint processes the segment, updates its TCP state and may schedule additional protocol events.

The core processes operations sequentially. The Android layer may insert real-time delays between steps to make playback observable, but these delays do not define the protocol's virtual time.

## State and command flow

```mermaid
sequenceDiagram
    actor Student
    participant UI as SimulationScreen
    participant VM as SimulationViewModel
    participant C as SimulationController
    participant E as SimulationEngine
    Student->>UI: Step
    UI->>VM: step()
    VM->>C: step()
    C->>E: Execute next event
    E-->>C: Event processed
    VM->>C: getSnapshot()
    C-->>VM: SimulationSnapshot
    VM-->>UI: Updated SimulationUiState
    UI-->>Student: Render virtual time and endpoint states
```

State snapshots expose values such as TCP state, sequence numbers, send/receive buffer usage and outstanding segments. The UI does not directly modify the internal fields of an endpoint.

The controller additionally exposes methods for transferring and reading data, changing network settings and retrieving logs. Those operations can be used in JVM tests before their corresponding UI controls are introduced.

## Experiment lifecycle

1. A controller initializes an experiment with a virtual network and two independent endpoints.
2. The student explicitly starts the connection.
3. The simulation advances via individual events or automatic playback.
4. Playback can be paused; bringing the Android app to the background also pauses playback.
5. Reset creates a fresh session with its original configuration and seed.

The current reset recreates the simulation session; it does not persist or restore a running experiment across application process death.

## Testing strategy

Test the simulation core independently from the Android presentation layer.

- **Engine tests:** verify event ordering, virtual timestamps and cancellation behavior.
- **Protocol tests:** verify state transitions, acknowledgments, retransmission and buffering.
- **Controller integration tests:** verify that the engine, network and endpoints work together through the public controller API.
- **UI tests (planned):** verify user actions, displayed snapshots and playback state.

Prefer fixed seeds and explicitly configured delivery conditions in network tests. Avoid relying on real-clock sleeps for core behavior.

## Design decisions and trade-offs

| Decision | Rationale | Trade-off |
| --- | --- | --- |
| Discrete-event simulation | Deterministic step-by-step exploration | Requires explicit scheduling of protocol timers |
| Pure Kotlin/JVM core | Testability and separation from Android | Adds a module boundary and snapshot mapping |
| Fixed client/server topology | Reduces initial implementation complexity | No arbitrary router or multi-host topology yet |
| Independent TCP endpoints | Makes asymmetric states visible | Requires separate state and timer management |
| Snapshots instead of mutable endpoints in the UI | Keeps UI state predictable | Requires mapping state after simulation operations |
| Incremental TCP implementation | Allows mechanisms to be implemented and tested individually | Not a complete or RFC-certified TCP stack |

## Future development

The next key architectural addition is a structured segment-event history. It should provide stable segment identities and distinguish sending, delivery, loss and retransmission so that the Android layer can render an accurate timeline and inspect historical segments.

Experiment configuration, persistent settings and additional protocol mechanisms can then build on the same core/controller boundary.

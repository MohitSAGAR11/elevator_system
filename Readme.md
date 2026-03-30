# 🛗 Elevator System — Low Level Design (LLD)

A clean, extensible elevator system built with core LLD design patterns: **Observer**, **Strategy**, and **State**. Manages multiple elevators, handles concurrent floor requests, and processes them in an efficient scan-based order.

---

## 📐 UML Class Diagram

```mermaid
classDiagram
    class ElevatorSystemDemo {
        +main(String)
    }

    class ElevatorSystem {
        -selectionStrategy: ElevatorSelectionStrategy
        -instance: ElevatorSystem
        -executorService: ExecutorService
        -elevators: Map~Integer, Elevator~
        +start(): void
        +shutdown(): void
        +selectFloor(int, int): void
        +getInstance(int): ElevatorSystem
        +requestElevator(int, Direction): void
    }

    class Request {
        +direction: Direction
        +source: RequestSource
        +targetFloor: int
    }

    class Elevator {
        +id: int
        +currentFloor: AtomicInteger
        +observers: List~ElevatorObserver~
        +state: ElevatorState
        +isRunning: boolean
        +upRequests: TreeSet~Integer~
        +downRequests: TreeSet~Integer~
        +addObserver(ElevatorObserver): void
        +stopElevator(): void
        +getDirection(): Direction
        +isRunning(): boolean
        +setCurrentFloor(int): void
        +notifyObservers(): void
        +setState(ElevatorState): void
        +addRequest(Request): void
        +move(): void
        +run(): void
    }

    class ElevatorObserver {
        <<interface>>
        +update(Elevator): void
    }

    class ElevatorSelectionStrategy {
        <<interface>>
        +selectElevator(List~Elevator~, Request): Optional~Elevator~
    }

    class NearestElevatorStrategy {
        +selectElevator(List~Elevator~, Request): Optional~Elevator~
        +isSuitable(Elevator, Request): boolean
    }

    class Display {
        +update(Elevator): void
    }

    class ElevatorState {
        <<interface>>
        +addRequest(Elevator, Request): void
        +getDirection(): Direction
        +move(Elevator): void
    }

    class IdleState {
        +addRequest(Elevator, Request): void
        +getDirection(): Direction
        +move(Elevator): void
    }

    class MovingUpState {
        +addRequest(Elevator, Request): void
        +getDirection(): Direction
        +move(Elevator): void
    }

    class MovingDownState {
        +addRequest(Elevator, Request): void
        +getDirection(): Direction
        +move(Elevator): void
    }

    class RequestSource {
        <<enumeration>>
        INTERNAL
        EXTERNAL
    }

    class Direction {
        <<enumeration>>
        UP
        IDLE
        DOWN
    }

    ElevatorSystemDemo --> ElevatorSystem
    ElevatorSystem --> ElevatorSelectionStrategy
    ElevatorSystem --> Elevator
    ElevatorSystem --> Request
    Request --> Direction
    Request --> RequestSource
    ElevatorSelectionStrategy <|.. NearestElevatorStrategy
    ElevatorObserver <|.. Display
    Elevator --> ElevatorState
    Elevator --> ElevatorObserver
    ElevatorState <|.. IdleState
    ElevatorState <|.. MovingUpState
    ElevatorState <|.. MovingDownState
```

---

## 🧩 LLD Design Patterns Used

### 1. 🔭 Observer Pattern

**Where:** `Elevator` ↔ `ElevatorObserver` ↔ `Display`

**Problem:** Multiple components (UI, logs, floor indicators) need to react when an elevator changes state or position — without the `Elevator` being tightly coupled to each of them.

**How it's applied:**
- `Elevator` maintains a `List<ElevatorObserver>` and calls `notifyObservers()` whenever its state changes.
- `Display` implements `ElevatorObserver` and updates itself by implementing `update(Elevator)`.
- New observers (e.g., loggers, alarm systems) can be added without touching `Elevator` code.

```
Elevator ──notifyObservers()──► ElevatorObserver.update(Elevator)
                                      └── Display
                                      └── Logger (extensible)
```

> **Benefit:** Decouples the elevator's core movement logic from all rendering/notification concerns.

---

### 2. 🧠 Strategy Pattern

**Where:** `ElevatorSystem` ↔ `ElevatorSelectionStrategy` ↔ `NearestElevatorStrategy`

**Problem:** When a floor request comes in, *which elevator* should respond? This logic can vary — nearest elevator, least loaded, round-robin, etc.

**How it's applied:**
- `ElevatorSelectionStrategy` is an interface with `selectElevator(List<Elevator>, Request)`.
- `NearestElevatorStrategy` implements it by picking the closest suitable elevator (also uses `isSuitable()` to filter ineligible elevators).
- `ElevatorSystem` holds a reference to the strategy and delegates selection to it — the system doesn't care *how* selection works.

```
ElevatorSystem.requestElevator()
    └── selectionStrategy.selectElevator(elevators, request)
            └── NearestElevatorStrategy  ← swappable!
```

> **Benefit:** Scheduling algorithms can be swapped or A/B tested at runtime without modifying the core system.

---

### 3. 🔄 State Pattern

**Where:** `Elevator` ↔ `ElevatorState` ↔ `IdleState` / `MovingUpState` / `MovingDownState`

**Problem:** An elevator's behavior when receiving a new request — or when deciding how to move — changes depending on whether it's idle, going up, or going down. Handling this with `if/else` chains becomes unmaintainable.

**How it's applied:**
- `ElevatorState` is an interface with `addRequest()`, `getDirection()`, and `move()`.
- Each concrete state encapsulates the behavior for that specific phase:
    - `IdleState`: transitions to a moving state when the first request arrives.
    - `MovingUpState`: processes all `upRequests` (scan upward), then switches to `MovingDownState`.
    - `MovingDownState`: processes all `downRequests` (scan downward), then switches back to idle.
- `Elevator.setState()` allows clean transitions between states.

```
Elevator.state ──► IdleState
                       └── on addRequest ──► MovingUpState
                                                 └── upRequests exhausted ──► MovingDownState
                                                                                   └── downRequests exhausted ──► IdleState
```

> **Benefit:** Each state class is small and focused. Adding a new state (e.g., `MaintenanceState`) requires no changes to `Elevator` itself.

---

### 4. 🏭 Singleton Pattern

**Where:** `ElevatorSystem`

The `ElevatorSystem` uses a singleton to ensure a single, centrally managed system coordinates all elevators. `getInstance(int)` provides controlled access to the shared instance.

---

### 5. 📦 Efficient Request Queue (SCAN Algorithm)

**Where:** `Elevator` — `upRequests: TreeSet<Integer>` and `downRequests: TreeSet<Integer>`

Rather than a naive FIFO queue, requests are split into two sorted sets:
- **UP requests** are served in ascending floor order.
- **DOWN requests** are served in descending floor order.
- The elevator fully clears one direction before reversing — mimicking a real elevator's SCAN/LOOK algorithm.

This avoids starvation and minimizes total travel distance.

---

## 🏗️ Core Entities

| Class / Interface | Type | Role |
|---|---|---|
| `ElevatorSystem` | Class (Singleton) | Central coordinator; manages all elevators and delegates requests |
| `Elevator` | Class | Core entity; tracks floor, state, requests, and observers |
| `Request` | Class | Encapsulates a floor request with direction and source |
| `Direction` | Enum | `UP`, `DOWN`, `IDLE` |
| `RequestSource` | Enum | `INTERNAL` (inside cab) or `EXTERNAL` (hall button) |
| `ElevatorState` | Interface | State pattern contract for elevator behavior |
| `IdleState` | Class | Behavior when elevator is stationary with no pending requests |
| `MovingUpState` | Class | Behavior when elevator is travelling upward |
| `MovingDownState` | Class | Behavior when elevator is travelling downward |
| `ElevatorSelectionStrategy` | Interface | Strategy contract for selecting which elevator handles a request |
| `NearestElevatorStrategy` | Class | Picks the closest suitable elevator |
| `ElevatorObserver` | Interface | Observer contract for elevator state change notifications |
| `Display` | Class | Concrete observer that renders elevator status |

---

## 🚀 Example Usage

```java
// Initialize system with 3 elevators
ElevatorSystem system = ElevatorSystem.getInstance(3);
system.start();

// External hall button pressed on floor 5 going UP
system.requestElevator(5, Direction.UP);

// Internal cab button pressed to go to floor 2
system.requestElevator(2, Direction.DOWN);

// System selects the best elevator via strategy and dispatches
```

---

## 🔌 Extending the System

| Goal | How |
|---|---|
| Add more elevators | Pass a higher count to `getInstance(n)` |
| Custom scheduling | Implement `ElevatorSelectionStrategy` and inject it |
| New state (e.g., Maintenance) | Implement `ElevatorState` — no changes to `Elevator` needed |
| New observer (e.g., logger) | Implement `ElevatorObserver` and call `addObserver()` |
| Emergency stop | Add `EmergencyState` implementing `ElevatorState` |

---

## 📁 Project Structure

```
elevator-system/
├── ElevatorSystemDemo.java       # Entry point
├── ElevatorSystem.java           # Singleton coordinator
├── Elevator.java                 # Core elevator entity
├── Request.java                  # Request value object
├── Direction.java                # UP / DOWN / IDLE enum
├── RequestSource.java            # INTERNAL / EXTERNAL enum
├── state/
│   ├── ElevatorState.java        # State interface
│   ├── IdleState.java
│   ├── MovingUpState.java
│   └── MovingDownState.java
├── strategy/
│   ├── ElevatorSelectionStrategy.java
│   └── NearestElevatorStrategy.java
└── observer/
    ├── ElevatorObserver.java
    └── Display.java
```

---

## 📚 Design Pattern Summary

```
┌─────────────────────────────────────────────────────────┐
│  Pattern          │  Classes Involved                    │
├─────────────────────────────────────────────────────────┤
│  Observer         │  Elevator, ElevatorObserver, Display │
│  Strategy         │  ElevatorSystem, Selection Strategy  │
│  State            │  Elevator, Idle/Up/Down State        │
│  Singleton        │  ElevatorSystem                      │
│  SCAN Algorithm   │  Elevator (TreeSet request queues)   │
└─────────────────────────────────────────────────────────┘
```
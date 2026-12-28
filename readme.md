# DistributedRideApp (`pwf`)

A distributed ride-booking application built with **Java RMI (Remote Method Invocation)** and a stateless **plain Java Swing** desktop client. The system is split into one client application (Passenger and Driver views) and three dedicated RMI servers, each managing its own thread-safe, append-only flat-file database while storing **zero data on the client side**.

---

## System Architecture

```mermaid
flowchart LR
    Client["Client (Plain Swing)\nNo local storage"]
    S1["Server 1: RideOptionServer\nReg: 1099 | Obj: 1109\nsrv1_db/"]
    S2["Server 2: DriverServer\nReg: 1100 | Obj: 1110\nsrv2_db/"]
    S3["Server 3: RideManagementServer\nReg: 1101 | Obj: 1111\nsrv3_db/"]

    Client -- "RideOptionService\n(options, pricing)" --> S1
    Client -- "DriverService\n(registration, >=4 drivers, avatars)" --> S2
    Client -- "RideManagementService\n(auth, booking, status, feedback)" --> S3
    S3 -- "Lazy RMI Lookup\n(auth, mode, log, feedback sync)" --> S2
```

Every server follows the same **2-file pattern**:
- `*Server.java` = RMI remote object + `main()` + pinned export port (`registryPort + 10`) + 1-line console log per call.
- `*Store.java` = `synchronized` append-only flat-file persistence.

| Component | Main Class | Ports (Registry / Object) | Storage Folder |
| --- | --- | --- | --- |
| **Server 1** (Ride Option Server) | `srv1.RideOptionServer` | `1099` / `1109` | `srv1_db/` (`ride_options.txt`) |
| **Server 2** (Driver Info Server) | `srv2.DriverServer` | `1100` / `1110` | `srv2_db/` (`drivers.txt`, `images/`) |
| **Server 3** (Ride Management Server) | `srv3.RideManagementServer` | `1101` / `1111` | `srv3_db/` (`clients_auth.txt`, `rides.txt`, `clients_rides.txt`) |
| **Client** (Java Swing) | `client.RideAppClient` | Connects to Servers 1–3 | None |

---

## Project Structure

```text
pwf/
├── compile.sh                          # Cleanly compiles src/*/*.java into out/ with -Xlint:all
├── .env.example                        # Template for LAN host/port configuration (copy to .env)
├── .env                                # Local host/port overrides (optional)
├── src/
│   ├── common/                         # 15 files: interfaces, DTOs, enums, shared helpers
│   │   ├── UserRole.java
│   │   ├── RideType.java
│   │   ├── RideMode.java
│   │   ├── RideStatus.java             # PENDING, ACCEPTED, REJECTED, COMPLETED
│   │   ├── FeedbackType.java
│   │   ├── Passenger.java
│   │   ├── Driver.java
│   │   ├── RideOption.java
│   │   ├── RideRequest.java
│   │   ├── UserSession.java            # Minimal role + passenger/driver wrapper
│   │   ├── RideOptionService.java
│   │   ├── DriverService.java
│   │   ├── RideManagementService.java
│   │   ├── EnvConfig.java              # .env / OS env loader
│   │   └── Helpers.java                # Shared sha256, now, sanitize, nextId, parseEnum, friendlyError
│   ├── srv1/                           # 2 files: Server 1 (Ride Options)
│   │   ├── RideOptionServer.java
│   │   └── RideOptionStore.java
│   ├── srv2/                           # 2 files: Server 2 (Driver Info)
│   │   ├── DriverServer.java
│   │   └── DriverStore.java
│   ├── srv3/                           # 2 files: Server 3 (Ride Management)
│   │   ├── RideManagementServer.java
│   │   └── RideStore.java
│   └── client/                         # 7 files: Plain Default Swing Client
│       ├── RideAppClient.java
│       ├── RmiClientConnector.java
│       ├── UiHelpers.java              # Shared runAsync, form rows, FeedbackBar, dialogs
│       ├── ValidationUtils.java        # Pre-RMI validators & 58 Algerian wilayas
│       ├── AuthPanel.java
│       ├── PassengerPanel.java
│       └── DriverPanel.java
├── srv1_db/ride_options.txt
├── srv2_db/drivers.txt & images/driver_1.png ... driver_8.png
├── srv3_db/clients_auth.txt, rides.txt, clients_rides.txt
├── final Project 2026.pdf
├── chat.md
└── readme.md
```

---

## Remote Interfaces (Current Contract)

| Server | Interface | Methods |
| --- | --- | --- |
| **Server 1** | `RideOptionService` | `getRideOptions(int passengerCount)`, `getRideOptionByType(RideType, int passengerCount)` |
| **Server 2** | `DriverService` | `registerDriver`, `authenticateDriver`, `getAvailableDrivers`, `getDriverById`, `updateDriverAvailability`, `recordRideForDriver`, `addDriverFeedback` |
| **Server 3** | `RideManagementService` | `login`, `registerPassenger`, `getPassengerById`, `determineRideMode`, `bookRide`, `getPassengerRideHistory`, `getLastRide`, `getDriverRideRequests`, `getDriverRideHistory`, `updateRideStatus`, `submitPassengerFeedback`, `submitDriverFeedback` |

---

## Key Details

- **Configuration precedence:** CLI arguments (`--srv1=ip:port --srv2=ip:port --srv3=ip:port`) > OS environment variables > `.env` (`SRV1_HOST`/`SRV1_PORT`, `SRV2_HOST`/`SRV2_PORT`, `SRV3_HOST`/`SRV3_PORT`) > built-in defaults (`localhost` and ports `1099`/`1100`/`1101`). Each server automatically sets `java.rmi.server.hostname` from its `SRV*_HOST` value when non-loopback and not passed via `-D`.
- **Exact 7-field `clients_rides.txt` format:** Server 3 strictly appends `Client N:` blocks containing only `Full Name`, `Phone Number`, `Email`, `Selected Driver`, `Ride Type`, `Ride Mode`, and `Feedback` (new block appended on booking as `Pending`, and again on feedback submission).
- **Live console logs for peer validation:** Every server prints a 1-line log for every incoming RMI call (including `Server 3 -> Server 2` hops during driver login, ride mode detection, booking/status notifications, and feedback sync).
- **Pinned RMI ports:** Each server exports its `UnicastRemoteObject` on `registryPort + 10` (`1109`, `1110`, `1111`), avoiding ephemeral firewall issues during multi-machine peer validation.
- **Plain default Swing + 2.5 s auto-refresh:** `AuthPanel`, `PassengerPanel`, and `DriverPanel` use standard Swing controls, a shared `UiHelpers.runAsync(...)` `SwingWorker` wrapper (plus a shared `FeedbackBar` and `RefreshData` record in `DriverPanel`), dynamic default scheduled pickup time (`now + 1 hour`), and a non-overlapping 2.5 s `javax.swing.Timer` poll.
- **Security & hygiene:** SHA-256 password hashing with constant-time comparison, password stripping before RMI transport, safe avatar filename resolution (5 MB cap), and zero client-side file storage.

---

## Build & Run

### 1. Compile

```bash
./compile.sh
```

(Or manually: `javac -Xlint:all -d out src/common/*.java src/srv1/*.java src/srv2/*.java src/srv3/*.java src/client/*.java`)

### 2. Start the Servers (Local)

Run each server in its own terminal (startup order does not matter thanks to Server 3's lazy lookup):

```bash
java -cp out srv1.RideOptionServer
java -cp out srv2.DriverServer
java -cp out srv3.RideManagementServer
```

### 3. Launch the Client

```bash
java -cp out client.RideAppClient
```

Or pass remote server endpoints directly:

```bash
java -cp out client.RideAppClient --srv1=<SRV1_IP>:1099 --srv2=<SRV2_IP>:1100 --srv3=<SRV3_IP>:1101
```

### 4. Multi-Machine Deployment (Peer Validation)

Copy `.env.example` to `.env` and fill in your server LAN IPs (or pass `-Djava.rmi.server.hostname=<ip>` and CLI arguments directly). Open TCP ports **`1099`, `1100`, `1101`** (registries) and **`1109`, `1110`, `1111`** (pinned RMI object ports) between machines:

```bash
# Machine 1 (Server 1)
java -Djava.rmi.server.hostname=<SRV1_IP> -cp out srv1.RideOptionServer 1099 srv1_db

# Machine 2 (Server 2)
java -Djava.rmi.server.hostname=<SRV2_IP> -cp out srv2.DriverServer 1100 srv2_db

# Machine 3 (Server 3 -> points to Server 2)
java -Djava.rmi.server.hostname=<SRV3_IP> -cp out srv3.RideManagementServer 1101 <SRV2_IP> 1100 srv3_db
```

---

## Seeded Data & Demo Credentials

- **Seeded Ride Options (`srv1_db/ride_options.txt`):** `STANDARD` (`350.0` DZD base, `+40.0` per extra passenger, `18 min`, `8.5 km`, max `6`) and `PREMIUM` (`650.0` DZD base, `+75.0` per extra passenger, `15 min`, `8.5 km`, max `6`).
- **Seeded Drivers (`srv2_db/drivers.txt`):** 8 sample drivers (`D-001`–`D-008`: 4 Standard, 4 Premium; 6 Available, 2 Scheduled Only — including 6-seat options `D-004` and `D-008`) with 128×128 PNG avatars (`driver_1.png`–`driver_8.png`).
- **Demo Driver Login:**
  - **Phone / Email:** `0550111222` or `karim.mansouri@example.com`
  - **Password:** `driver123`
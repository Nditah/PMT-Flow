# PMT-Flow

[![tests](https://github.com/nditah/pmt-flow/actions/workflows/tests.yml/badge.svg)](https://github.com/nditah/pmt-flow/actions/workflows/tests.yml)
[![Java](https://img.shields.io/badge/Java-25-007396?logo=openjdk&logoColor=white)](https://docs.oracle.com/en/java/javase/25/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Camunda](https://img.shields.io/badge/Camunda-8.9-FC5D0D)](https://docs.camunda.io/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Kafka](https://img.shields.io/badge/Kafka-4.4-231F20?logo=apachekafka&logoColor=white)](https://kafka.apache.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)
[![Elasticsearch](https://img.shields.io/badge/Elasticsearch-9.2-005571?logo=elasticsearch&logoColor=white)](https://www.elastic.co/elasticsearch)
[![Prometheus](https://img.shields.io/badge/Prometheus-3.15-E6522C?logo=prometheus&logoColor=white)](https://prometheus.io/)
[![Grafana](https://img.shields.io/badge/Grafana-13-F46800?logo=grafana&logoColor=white)](https://grafana.com/)
[![OpenTelemetry](https://img.shields.io/badge/OpenTelemetry-traces-000000?logo=opentelemetry&logoColor=white)](https://opentelemetry.io/)
[![License](https://img.shields.io/badge/license-MIT-blue)](#license)

A vertical slice of a prepaid petroleum ledger. One Spring Boot process holds a distributor's balance, reserves depot stock, waits for a physical gate-out, and either captures the funds or compensates. Camunda 8 runs the saga. Postgres is the system of record. Kafka receives the events only after the database commit.

Java 25 · Spring Boot 4.2 · Camunda 8.9 · PostgreSQL 18 · Kafka 4.4

## The problem

A distributor orders product against a prepaid balance. The money has to be held before a truck is loaded, and released if the depot cannot supply the product or the truck never leaves. The hold, the stock reservation, and the domain event have to commit together. Running the same Zeebe job twice must not debit the balance twice.

## Architecture

```
POST /api/v1/orders
        │
        ▼
 OrderService ── one transaction ── idempotency row + start process
        │
        ▼
 Camunda 8  order-to-authorize
        │
        ├── hold-prepaid-balance     LedgerService + outbox
        ├── reserve-stock            StockService + outbox
        ├── assign-haulage-waybill   stub, retried with Resilience4j
        ├── event-based gateway      gate-out message  vs  2h timer
        ├── capture-funds            ledger + outbox
        └── compensation             release-stock, release-funds
                │
                ▼
         outbox_event  ──relay──►  Kafka topic pmt-flow-events
```

Packages follow the features, not a layer cake:

| Package | Responsibility |
|---|---|
| `ledger` | Balances, holds, double-entry rows. `SELECT FOR UPDATE`. Sealed `LedgerResult`. |
| `stock` | Batch reservation. Idempotent on the Zeebe job key. |
| `order` | HTTP, idempotency key, the `OrderProcess` port. |
| `workflow` | Thin job workers. `WorkflowActions` is the transaction boundary. |
| `outbox` | Insert with the domain change. A scheduled relay publishes. |

Workers do not publish to Kafka. They call one application method. That method commits the domain row and the outbox row, or neither.

## Project structure

```
pmt-flow
├── .github/workflows/tests.yml          # ./mvnw test on every push and pull request
├── docker-compose.yml                   # Postgres, Camunda, Kafka, observability, the app
├── scripts/demo-outcomes.py             # the four saga outcomes, from a known seed
├── src/main/java/com/pmtflow
│   ├── ledger/                          # balances, holds, journal. No BPMN, no Kafka
│   ├── stock/                           # batch reservation, idempotent on the job key
│   ├── order/                           # HTTP, idempotency key, OrderProcess port
│   ├── workflow/                        # job workers and the transaction boundary
│   ├── outbox/                          # append in the business transaction, relay after
│   └── shared/                          # API errors and Jackson
├── src/main/resources
│   ├── bpmn/order-to-authorize.bpmn
│   └── db/migration/                    # Flyway V1 ledger, V2 stock and seed, V3 fingerprint
├── src/test/java/com/pmtflow             # slice, Postgres, and Camunda process tests
└── docs/                                # the lessons, then docs/adr
```

## UML

### Use cases

The distributor places the order. The depot confirms gate-out. The timer releases a reservation that nobody confirmed. Insufficient funds and a short batch are how **Place prepaid order** ends, not extra requests.

```mermaid
flowchart LR
  distributor([Distributor])
  depot([Depot])
  timer([Two-hour timer])

  subgraph pmt [PMT-Flow]
    placeOrder([Place prepaid order])
    gateOut([Confirm gate-out])
    release([Release reservations])
    noFunds([Reject insufficient funds])
    noStock([Reject out of stock])
  end

  distributor --> placeOrder
  depot --> gateOut
  timer --> release
  placeOrder -.-> noFunds
  placeOrder -.-> noStock
```

### Classes

```mermaid
classDiagram
    direction LR
    class OrderController
    class OrderService
    class OrderPlacement
    class OrderProcess {
      <<interface>>
    }
    class CamundaOrderProcess
    class WorkflowActions
    class LedgerService
    class StockService
    class OutboxService
    class OutboxRelay
    class LedgerResult {
      <<sealed>>
      FundsHeld
      InsufficientFunds
      FundsCaptured
      FundsReleased
    }

    OrderController --> OrderService
    OrderService --> OrderPlacement
    OrderPlacement --> OrderProcess
    CamundaOrderProcess ..|> OrderProcess
    WorkflowActions --> LedgerService
    WorkflowActions --> StockService
    WorkflowActions --> OutboxService
    LedgerService --> LedgerResult
    OutboxRelay --> OutboxService
```

`OrderController` never touches the ledger. Workers never touch Kafka. `OutboxRelay` is the only producer.

### Place order, then hold

```mermaid
sequenceDiagram
    participant API as OrderController
    participant S as OrderService
    participant P as OrderPlacement
    participant Z as Camunda
    participant W as HoldFundsWorker
    participant A as WorkflowActions
    participant L as LedgerService
    participant O as OutboxService
    participant R as OutboxRelay
    participant K as Kafka

    API->>S: place(Idempotency-Key, body)
    S->>P: start, one transaction
    P->>P: insert idempotency row
    P->>Z: start order-to-authorize
    Z->>W: job hold-prepaid-balance
    W->>A: holdFunds
    A->>L: holdFunds
    alt balance covers the amount
        A->>O: append DistributorBalanceHeld
    else insufficient funds
        L-->>A: InsufficientFunds
    end
    Note over A,O: domain row and outbox row commit together
    R->>K: topic pmt-flow-events
```

A duplicate key loses the insert, and `OrderService` returns the stored order. That path is [Module 4](docs/04-API-Idempotency.md).

### Hold lifecycle

```mermaid
stateDiagram-v2
    [*] --> HELD: hold-prepaid-balance
    HELD --> CAPTURED: gate-out
    HELD --> RELEASED: out of stock or timeout
    CAPTURED --> [*]
    RELEASED --> [*]
```

A hold is never reopened. Replay of a captured or released hold returns the previous result. [Module 2](docs/02-Transactional-Core.md).

## Run it

Requirements: Docker, and JDK 25 if you run the app on the host. Copy the env file once:

```bash
cp .env.example .env
```

### Everything in Docker

```bash
docker compose up -d --build
docker compose logs -f pmt-flow-app
```

Wait until the log says `Started PmtFlowApplication` and `Deployed Processes: <order-to-authorize`.

### Infrastructure in Docker, app on the host

```bash
docker compose up -d postgres pgadmin kafka kafka-ui camunda elasticsearch prometheus grafana tempo otel-collector
./mvnw spring-boot:run
```

Flyway runs on application startup. A separate `flyway:migrate` is not required.

### Walk every outcome

The API generates the order reference (`ORD-` plus 8 hex characters). The Idempotency-Key, the body, the end event, and the balances below are fixed. Run the cases in this order. Each one leaves the ledger in the state the next one assumes.

One command does the reset, the four orders, the gate-out, and the clock pin, then checks the end events and the final balances:

```bash
python3 scripts/demo-outcomes.py
```

It cancels whatever is still running, restores the seed, and puts the broker clock back when it finishes. Recreate Camunda first if this stack was started before clock control was turned on (`CAMUNDA_SYSTEM_CLOCKCONTROLLED=true` in `docker-compose.yml`):

```bash
docker compose up -d --force-recreate --no-deps camunda
docker restart pmt-flow-app
```

Wait until the app log says `Deployed Processes: <order-to-authorize`. Operate login is `demo` / `demo`.

#### Seed, before any order

| What | Value |
|---|---|
| Distributor | `dist-001` |
| Currency | `NGN` |
| Available / held | `100000.0000` / `0.0000` |
| `APAPA` / `SAE-15W40` / `BATCH-2026-001` | quantity `1000` |
| `APAPA` / `GREASE-LI` / `BATCH-2026-002` | quantity `500` |

`GREASE-LI` is unused by these four cases. It stays at 500.

#### 1. Rejected: insufficient funds

`200000.00` is more than the available balance. Nothing is reserved.

```bash
curl -sS -D - -X POST http://localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-insufficient-funds' \
  -d '{"distributorId":"dist-001","amount":"200000.00","currency":"NGN","depotCode":"APAPA","sku":"SAE-15W40","quantity":1}'
```

`202`. In Operate the token is on **Rejected: Insufficient Funds**. History stops at Hold Prepaid Balance. Available stays `100000.0000`, held stays `0`, stock stays `1000`.

![Rejected: insufficient funds](docs/images/operate-insufficient-funds.png)

#### 2. Rejected: out of stock

The hold fits. The depot does not have 5000 litres, so the hold is compensated.

```bash
curl -sS -D - -X POST http://localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-out-of-stock' \
  -d '{"distributorId":"dist-001","amount":"1000.00","currency":"NGN","depotCode":"APAPA","sku":"SAE-15W40","quantity":5000}'
```

`202`. Token on **Rejected: Out of Stock**. History includes Release Funds. Balances and stock are back to the seed.

![Rejected: out of stock](docs/images/operate-out-of-stock.png)

#### 3. Dispatched and settled

```bash
curl -sS -D - -X POST http://localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-happy-path' \
  -d '{"distributorId":"dist-001","amount":"1000.00","currency":"NGN","depotCode":"APAPA","sku":"SAE-15W40","quantity":5}'
```

`202`, with an `orderReference`. Operate waits on **Await Gate-Out or Timeout**. Then:

```bash
curl -sS -D - -X POST http://localhost:8080/api/v1/gate-out \
  -H 'Content-Type: application/json' \
  -d '{"orderReference":"ORD-........"}'
```

`204`. Token on **Dispatched & Settled**. Available is `99000.0000`, held is `0`, `SAE-15W40` is `995`.

Sending the same key and the same body again returns `202` and the same `orderReference`. No second process. Changing `quantity` to `6` with that same key returns `422`. Omitting `Idempotency-Key` returns `400`.

![Dispatched and settled](docs/images/operate-happy-path.png)

#### 4. Timed out: reservations released

```bash
curl -sS -D - -X POST http://localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-timeout' \
  -d '{"distributorId":"dist-001","amount":"2500.00","currency":"NGN","depotCode":"APAPA","sku":"SAE-15W40","quantity":4}'
```

`202`. Wait until Operate shows **Await Gate-Out or Timeout**. Do not call gate-out. Pin the broker clock three hours ahead so the `PT2H` timer is due, then put the clock back:

```bash
python3 - <<'PY'
import json, time, urllib.request
stamp = int((time.time() + 3 * 60 * 60) * 1000)
req = urllib.request.Request(
    "http://localhost:8088/v2/clock",
    data=json.dumps({"timestamp": stamp}).encode(),
    method="PUT",
    headers={"Content-Type": "application/json"},
)
urllib.request.urlopen(req).close()
print("pinned", stamp)
PY
# after Operate shows Timed Out: Reservations Released
curl -sS -X POST http://localhost:8088/v2/clock/reset
```

History runs through **2h Gate-Out Timeout**, **Release Funds**, **Release Stock**, and ends on **Timed Out: Reservations Released**. The 2500 hold and the 4 units of stock are given back. Available is still `99000.0000` (only the happy-path capture remains), held is `0`, `SAE-15W40` is still `995`.

![Timed out: reservations released](docs/images/operate-timeout.png)

Kafka UI at <http://localhost:8085> shows `pmt-flow-events` for the orders that moved money or stock. The insufficient-funds order publishes nothing, because no hold was written.

The pictures above are one run of `scripts/demo-outcomes.py`. A new run prints new order references and process keys. The end-event names, the amounts, and the balances do not change.

| Surface | URL |
|---|---|
| API and actuator | <http://localhost:8080> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| Camunda Operate (`demo` / `demo`) | <http://localhost:8088/operate> |
| pgAdmin (`demo@pmtflow.dev` / `demo`) | <http://localhost:5050> |
| Kafka UI | <http://localhost:8085> |
| Prometheus | <http://localhost:9090> |
| Grafana (anonymous admin) | <http://localhost:3000> |
| Tempo | <http://localhost:3200> |

Swagger UI lists `POST /api/v1/orders` and `POST /api/v1/gate-out`. The examples are the happy-path body. The other three bodies are in the walkthrough above. OpenAPI JSON is at <http://localhost:8080/v3/api-docs>.

pgAdmin is already pointed at the Compose Postgres. The server is named **PMT-Flow**. Its login is the `POSTGRES_USER` in `.env`, and the password file is written when the container starts. Open `distributor_balance`, `funds_hold`, `ledger_entry`, `stock_batch`, `stock_reservation`, `outbox_event`, and `idempotency_record`. After the walkthrough those tables should show available `99000.0000`, held `0.0000`, and `SAE-15W40` quantity `995`. The insufficient-funds order does not appear in `funds_hold`.

![Balances, stock, holds, and ledger rows after the four outcomes](docs/images/pgadmin-ledger.png)

![Swagger UI, happy-path example](docs/images/swagger-place-order.png)

Elasticsearch is Camunda's secondary store. Operate is the UI over those indices. A raw index browser would show Zeebe records, not the ledger, so this stack does not add one.

Operate is published on host port **8088**. Inside the Camunda container it is port 8080, which is why the app in Compose uses `http://camunda:8080` and the app on the host uses `http://localhost:8088`.

Seed data is one distributor, `dist-001`, with 100,000.0000 NGN available, and batch `BATCH-2026-001` of `SAE-15W40` at `APAPA` (quantity 1000).

## Tests

```bash
./mvnw test
```

Postgres comes from Testcontainers. The saga tests start a Camunda test runtime, so Docker has to be running.

| Test | What it proves |
|---|---|
| `LedgerServiceTest` | Hold, capture, release, replay, and 10 concurrent holds of the full balance (1 success, 9 rejections). |
| `WorkflowActionsTest` | The outbox row is written with the hold, a replay does not write a second event, and stock release is idempotent. |
| `OrderServiceTest` | One Idempotency-Key starts one process, including under 8 concurrent callers. A different body is rejected. |
| `OrderApiTest` | Validation and the gate-out call. |
| `OrderToAuthorizeProcessTest` | Happy path, insufficient funds, stock compensation, and the gate-out timer. |

## Documentation

The lessons are a reading of this repository. Start at the syllabus and finish at the capstone, which walks the four outcomes against the classes above.

| | Lesson | What it walks |
|---|---|---|
| 0 | [Syllabus](docs/00-Course-Syllabus.md) | What you will be able to do |
| 1 | [Introduction](docs/01-Introduction.md) | The business and the package map |
| 2 | [Transactional core](docs/02-Transactional-Core.md) | The lock, the sealed result, the hold states |
| 3 | [Saga orchestration](docs/03-Saga-Orchestration.md) | BPMN, workers, compensation, the timer |
| 4 | [API idempotency](docs/04-API-Idempotency.md) | The Idempotency-Key race |
| 5 | [Transactional outbox](docs/05-Transactional-Outbox.md) | One commit, then Kafka |
| 6 | [Testing](docs/06-Testing-Distributed-Systems.md) | What each test is allowed to assume |
| 7 | [Observability](docs/07-Observability.md) | Traces, metrics, Operate |
| 8 | [Dependencies](docs/08-Dependencies.md) | Pom banners and the Compose service each one talks to |
| 9 | [Containerization](docs/09-Containerization.md) | One command, two addresses for the broker |
| 10 | [Close the loop](docs/10-Close-the-Loop.md) | All four outcomes, end to end |

Decisions that are easy to argue with:

- [ADR-001 Modular monolith](docs/adr/001-modular-monolith.md)
- [ADR-002 Pessimistic locking](docs/adr/002-pessimistic-locking.md)
- [ADR-003 Job-key idempotency](docs/adr/003-job-key-idempotency.md)
- [ADR-004 BPMN errors vs incidents](docs/adr/004-bpmn-errors-vs-incidents.md)
- [ADR-005 Event-based gateway](docs/adr/005-event-based-gateway.md)
- [ADR-006 Idempotency key](docs/adr/006-idempotency-key.md)
- [ADR-007 Transactional outbox](docs/adr/007-transactional-outbox.md)
- [ADR-008 Test boundaries](docs/adr/008-test-boundaries.md)

Read these four files with the lessons:

1. `src/main/resources/bpmn/order-to-authorize.bpmn`
2. `ledger/application/LedgerService.java`
3. `workflow/application/WorkflowActions.java`
4. `order/application/OrderService.java`

## License

MIT

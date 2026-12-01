# Module 1 — Introduction

You are at the start. This lesson is the map. Later lessons walk each room.

## Objective

Name the four steps of a successful order, and name the Java package that owns each fact those steps write.

## Words

| Word | Meaning in this course |
|---|---|
| Distributor | A customer who has already paid. The money sits in our database as a balance, in Nigerian naira (`NGN`). |
| Hold | Move part of that balance from "available" to "held" so a second order cannot spend it. |
| Depot | The warehouse. This course uses the depot code `APAPA`. |
| Batch | One physical lot of a product, with a quantity on hand. `SAE-15W40` / `BATCH-2026-001` starts at 1000. |
| Gate-out | The moment a truck physically leaves the depot. Until then the order is waiting. |
| Process | The ordered list of steps for one order, remembered by Camunda even if the Java process restarts. |
| Token | The marker Operate draws on the current step. One token, one order. |
| Operate | The web page at <http://localhost:8088/operate> where you watch the token. Login `demo` / `demo`. |
| Package | A Java package under `com.pmtflow`. Each package is allowed to know one kind of fact. |

Camunda is the workflow engine. Postgres is the database that holds the money and the stock. Kafka is the log other systems can read after a change has been committed. You will open each of those in later lessons. For now, know which one owns which fact.

## The business

PMT sells lubricants to distributors who have already paid. An order has to do four things, and they do not happen at the same moment:

1. Hold the money.
2. Reserve the stock at the depot.
3. Wait, sometimes for hours, until the truck leaves.
4. Capture the money, which means the held amount leaves the balance for good.

If the depot cannot supply the product, the held money goes back to available. If the truck never leaves, the held money and the reserved stock both go back. A single REST handler that updated one row would have to guess a future that has not happened yet. The wait is the reason this is a process and a set of database transactions, one per step.

## Who starts each path

Two people and one timer. The distributor places the order. Someone at the depot confirms that the truck left. If nobody confirms within two hours, the timer puts the reservations back.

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

| Path | Who starts it | Where the token stops |
|---|---|---|
| Place prepaid order | Distributor, `POST /api/v1/orders` | **Await Gate-Out or Timeout** |
| Reject insufficient funds | The same request, when the balance is too small | **Rejected: Insufficient Funds** |
| Reject out of stock | The same request, when the batch is too small | **Rejected: Out of Stock** |
| Confirm gate-out | Depot, `POST /api/v1/gate-out` with the order reference | **Dispatched & Settled** |
| Release reservations | The two-hour timer, if gate-out never arrives | **Timed Out: Reservations Released** |

Insufficient funds and out of stock are endings of the same request, place order. The sample JSON for each row is in the README, in "Walk every outcome".

## Which package owns which fact

Everything in this repository runs in one Spring Boot process. The packages are the boundaries. Open each one and say what it is allowed to know:

| Package | It owns | It does not know |
|---|---|---|
| `com.pmtflow.ledger` | Balances, holds, journal rows | The process diagram, Kafka |
| `com.pmtflow.stock` | Batches and stock reservations | Kafka, HTTP |
| `com.pmtflow.order` | The HTTP contract, and how to start or message the process | How a balance is locked |
| `com.pmtflow.workflow` | The workers that Camunda calls, and the transaction around each step | How HTTP idempotency keys are stored |
| `com.pmtflow.outbox` | The events waiting to be sent, and the relay that sends them | BPMN |
| `com.pmtflow.shared` | JSON dates, and the translation of exceptions into HTTP status codes | Business rules |

`PmtFlowApplication` deploys `src/main/resources/bpmn/order-to-authorize.bpmn` at startup with `@Deployment`. That annotation is what puts the process into Camunda. With it missing, Operate stays empty however correct the file is.

## Exercise

Start the stack with the README. Place one order for distributor `dist-001`, amount `1000.00`, sku `SAE-15W40`, quantity `5`. Open Operate and read the label under the token.

## What you should find

The token is on **Await Gate-Out or Timeout**. The order reference in the response looks like `ORD-` plus eight hex characters. You do not call gate-out yet. Module 3 explains why the token waits there.

## Done when

You can name the package that owns the balance (`ledger`), the package that owns the workers (`workflow`), and the Operate label a normal order waits on.

## Further reading

- README, sections "Project structure" and "UML"
- [ADR-001](adr/001-modular-monolith.md) — why this is one deployable

Next: [Module 2 — The transactional core](02-Transactional-Core.md)

# Module 3 — Saga orchestration

You can hold, capture, and release a balance. This lesson is the process that calls those methods in order, and undoes the ones that already succeeded when a later step cannot.

## Objective

Follow one order from `POST /api/v1/orders` to an end event, and name the Java worker for each step.

## Words

| Word | Meaning in this course |
|---|---|
| BPMN | The diagram file `src/main/resources/bpmn/order-to-authorize.bpmn`. It is the source of the process, the way a `.java` file is the source of a class. |
| Zeebe | The part of Camunda that runs the diagram, hands steps to Java, and remembers where the token is. |
| Worker | A Spring bean with `@JobWorker`. Zeebe calls it when the token reaches a task whose type matches the annotation. |
| Job type | The string shared by the diagram and the annotation, for example `hold-prepaid-balance`. The two spellings have to be identical. |
| Service task | A step in the diagram that Zeebe gives to a worker. |
| Event-based gateway | A wait with two possible next steps. The first event to arrive wins, and the other is cancelled. |
| Message | A named signal from outside the process. Gate-out is the message `depot-gate-out`. |
| Correlation key | The value that picks which waiting process receives the message. Here it is `orderReference`. |
| Timer | A duration written on the diagram. `PT2H` means two hours. |
| BPMN error | A named business ending, such as `INSUFFICIENT_FUNDS`. The diagram draws where the token goes. |
| Incident | Zeebe's record that a step failed for a technical reason and a person should look. The token stays on that step. |
| Compensation | The undo steps for work that already committed. Releasing a hold is compensation. |
| Saga | A process made of local transactions, with a compensation for each one that succeeded. This order is a saga. |

## From the HTTP call to the first task

Open `order/infrastructure/CamundaOrderProcess.java`.

`startOrder` creates one instance of the process `order-to-authorize`. The variables on that instance are the only data the workers receive:

`orderReference`, `distributorId`, `amount`, `currency`, `depotCode`, `sku`, `quantity`.

Each worker reads that map by those names. A typo in one worker and the job fails. Operate then shows an incident on that task.

`confirmGateOut` does not call the ledger. It publishes the message `depot-gate-out`, correlation key `orderReference`, variable `gateOutAt`, time to live ten minutes. The gateway is waiting for that name and that key. The HTTP call that does this is `POST /api/v1/gate-out`.

## The happy path

Open the BPMN file. The process id is `order-to-authorize`. A successful order walks a straight line:

1. `hold-prepaid-balance` — `HoldFundsWorker` calls `WorkflowActions.holdFunds`.
2. `reserve-stock` — `ReserveStockWorker` calls `WorkflowActions.reserveStock`.
3. `assign-haulage-waybill` — `AssignHaulageWorker` invents a truck id and a waybill number. There is no haulage system behind it. Resilience4j tries the stub three times, 50 milliseconds apart, so you can see a retry at the edge of the process.
4. The gateway **Await Gate-Out or Timeout**. The token sits here. The active element id is `Gateway_WaitGateOut`.
5. `capture-funds` — `CaptureFundsWorker`, after the gate-out message arrives.
6. End event **Dispatched & Settled**, id `End_Dispatched`.

The gateway races the message against the timer `PT2H`. The first one to arrive cancels the other. An event-based gateway is the right shape for "either this message or this timer." A parallel gateway would run both.

## Stock, while the token is moving

`StockService.reserveStock` locks a batch with `findAndLockAvailableBatch` and deducts the quantity in that same transaction. When no batch covers the quantity, `ReserveStockWorker` throws the BPMN error `STOCK_UNAVAILABLE`.

On the happy path the litres stay deducted. `stock_reservation.status` stays `RESERVED`. There is no later "consume" step. The deduction at reserve time is the consumption. Compensation is the only path that adds the quantity back and sets the reservation to `RELEASED`.

## Two kinds of failure

A business ending is a BPMN error. The worker calls `newThrowErrorCommand`, and the diagram routes the token:

- `INSUFFICIENT_FUNDS` goes to **Rejected: Insufficient Funds**. Nothing was reserved, so there is nothing to undo.
- `STOCK_UNAVAILABLE` fires the compensation attached to the hold, which runs `release-funds`, and ends at **Rejected: Out of Stock**.

A `RuntimeException` is a technical failure. Zeebe retries the job, then raises an incident. The workers leave those exceptions alone. An incident means a person should look. A rejected order means the business rule fired and the process finished.

## Compensation

`Hold_Funds` and `Reserve_Stock` have compensation boundary events. The handlers are the job types `release-funds` and `release-stock`. When a later step asks the process to undo, Zeebe runs those handlers for the steps that completed.

`WorkflowActions.releaseStock` returns false when the reservation is already `RELEASED`, and then it writes no second event. A repeated undo adds the litres back once.

The timeout takes the same undo path. The timer fires, the process compensates stock and funds, and the token stops on **Timed Out: Reservations Released**.

| Job type | Worker | Business error it throws |
|---|---|---|
| `hold-prepaid-balance` | `HoldFundsWorker` | `INSUFFICIENT_FUNDS` |
| `reserve-stock` | `ReserveStockWorker` | `STOCK_UNAVAILABLE` |
| `assign-haulage-waybill` | `AssignHaulageWorker` | none |
| `capture-funds` | `CaptureFundsWorker` | none |
| `release-funds` | `ReleaseFundsWorker` | none, this is compensation |
| `release-stock` | `ReleaseStockWorker` | none, this is compensation |

## What the four endings look like

These Operate pictures are one run of the sample data in the [README](../README.md). A new run prints a new order reference. The end-event names stay the same.

Insufficient funds. History stops at Hold Prepaid Balance. Stock is never reserved.

![Rejected: insufficient funds](images/operate-insufficient-funds.png)

Out of stock. History includes Release Funds. The token stops on **Rejected: Out of Stock**.

![Rejected: out of stock](images/operate-out-of-stock.png)

Gate-out. The token stops on **Dispatched & Settled**.

![Dispatched and settled](images/operate-happy-path.png)

No gate-out within two hours. History includes Release Funds and Release Stock. The token stops on **Timed Out: Reservations Released**.

![Timed out: reservations released](images/operate-timeout.png)

## Exercise

Run `OrderToAuthorizeProcessTest`. Then run `python3 scripts/demo-outcomes.py` against the Compose stack and open the insufficient-funds instance in Operate.

## What you should find

The process test covers the happy path, insufficient funds, out of stock, and the timer. The demo script's first order ends on **Rejected: Insufficient Funds** with no stock reservation. The other three orders are the pictures above.

## Done when

You can point at the worker for each of the six job types, and you can say which endings undo work. Insufficient funds undoes nothing. Out of stock releases the hold. The timeout releases the hold and the stock.

## Further reading

- [ADR-004](adr/004-bpmn-errors-vs-incidents.md)
- [ADR-005](adr/005-event-based-gateway.md)

Previous: [Module 2](02-Transactional-Core.md) · Next: [Module 4 — API idempotency](04-API-Idempotency.md)

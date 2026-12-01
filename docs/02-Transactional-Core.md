# Module 2 — The transactional core

You know an order holds money before a truck leaves. This lesson is the hold itself: one balance row, locked, changed once, and written to a journal.

## Objective

Show that two concurrent holds of the same balance cannot both succeed, and that repeating a hold with the same job key does not insert a second row.

## Words

| Word | Meaning in this course |
|---|---|
| Transaction | A group of database writes that commit together or roll back together. `@Transactional` on a Spring method is that group. |
| Available | Money the distributor can still spend. Column `distributor_balance.available`. |
| Held | Money reserved for an order in progress. Column `distributor_balance.held`. |
| Capture | The truck has left. Held money is removed. It does not return to available. |
| Release | The order will not complete. Held money moves back to available. |
| Job key | The number the workflow engine assigns to one attempt of a task. `holdFunds` uses it so a repeated attempt finds the hold it already wrote. Module 3 shows where that number comes from. |
| Reservation id | The id of one hold row. Capture and release look the hold up by this id. |
| Journal | The table `ledger_entry`. Each balance change adds one row. Rows are never updated. |

## Read this first

`ledger/application/LedgerService.java` and `ledger/persistence/DistributorBalance.java`.

`holdFunds` runs in one transaction and does three things:

1. It looks up an existing hold by the job key. When one exists, it returns `FundsHeld` and writes nothing.
2. It locks the distributor's balance for that currency with `lockByDistributorAndCurrency`. The SQL is `SELECT … FOR UPDATE`. The lock is the pair `(distributor_id, currency)`. Two holds on `dist-001` / `NGN` take the lock one at a time.
3. It compares the requested amount with `available`. The comparison fails by returning `InsufficientFunds`. The comparison succeeds by calling `balance.applyHold`, which subtracts the amount from `available` and adds it to `held`, then inserting one `funds_hold` row and one `ledger_entry` row of type `HOLD`.

`applyCapture` only subtracts from `held`. The money has left. `applyRelease` subtracts from `held` and adds the same amount back to `available`.

The return type is the sealed interface `LedgerResult`. A sealed interface lists every subtype in the source file, so a `switch` has to handle each one. The subtypes are `FundsHeld`, `InsufficientFunds`, `FundsCaptured`, and `FundsReleased`. `HoldFundsWorker` switches on the first two. There is no boolean status to misread.

A missing distributor throws `IllegalStateException`. That means the seed data is wrong, or the caller named a distributor we have no row for. Module 3 shows what the workflow engine does with an exception like that. An insufficient balance is a returned value, because "the customer cannot afford this" is an expected ending.

`captureFunds` and `releaseFunds` find the hold by `reservationId`. When the status is already `CAPTURED`, capture returns `FundsCaptured` and writes nothing. When the status is already `RELEASED`, release returns `FundsReleased` and writes nothing. Capturing a released hold throws. Releasing a captured hold throws. The status moves from `HELD` to one terminal status and stays there.

```mermaid
stateDiagram-v2
    [*] --> HELD: holdFunds
    HELD --> CAPTURED: captureFunds
    HELD --> RELEASED: releaseFunds
    CAPTURED --> [*]
    RELEASED --> [*]
```

## Why the lock matters

`available` is a column. Two transactions can both read 100,000, both decide the hold fits, and both write, unless the second one waits. `FOR UPDATE` makes the second transaction wait until the first commits, then read the reduced balance.

`LedgerServiceTest.concurrentHolds_onlyOneSucceedsWhenEachNeedsTheFullBalance` starts 10 threads. Each asks for the entire 100,000 NGN. The test expects 1 `FundsHeld`, 9 `InsufficientFunds`, and one row in `funds_hold`.

## What this class leaves to a later lesson

`LedgerService` does not write an event for Kafka. The event is written by the caller, in the same transaction, which is Module 5. The ledger stays free of both the process diagram and the message broker.

## Where the rows land

After the README walkthrough, pgAdmin at <http://localhost:5050> (`demo@pmtflow.dev` / `demo`) shows the book of record. The server **PMT-Flow** is already registered.

| Table | What the four sample orders leave |
|---|---|
| `distributor_balance` | One row, `dist-001` / `NGN`, available `99000.0000`, held `0.0000` |
| `funds_hold` | `CAPTURED` for the settled order, `RELEASED` for out-of-stock and timeout. The insufficient-funds order has no row. |
| `ledger_entry` | A `HOLD` for every hold that was written, then a `CAPTURE` or a `RELEASE` |

![Ledger, stock, holds, and journal after the four outcomes](images/pgadmin-ledger.png)

## Exercise

In `LedgerServiceTest`, change the concurrent hold amount from 100,000 to 50,000. Predict the counts, run the test, then put 100,000 back.

## What you should find

The lock runs the ten threads one after another. The first takes 50,000 and leaves 50,000 available. The second takes the rest. The other eight see 0 and return `InsufficientFunds`. That is 2 `FundsHeld`, 8 `InsufficientFunds`, and two rows in `funds_hold`. At 100,000 the same test is 1 success and 9 rejections.

## Done when

You can say why a second call with the same job key inserts nothing, and why a hold moves from `HELD` to either `CAPTURED` or `RELEASED` and never back.

## Further reading

- [ADR-002](adr/002-pessimistic-locking.md)
- [ADR-003](adr/003-job-key-idempotency.md)
- README, section "Hold lifecycle"

Previous: [Module 1](01-Introduction.md) · Next: [Module 3 — Saga orchestration](03-Saga-Orchestration.md)

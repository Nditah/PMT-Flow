# Module 10 — Close the loop

You have the words and the classes. This lesson runs all four endings and asks you to name them without the diagram open. It is the last module.

## Objective

Explain every outcome of one order: who started it, which class ran, which table changed, and which event was published.

## Words you should now be able to use

Hold, capture, release, job key, reservation id, token, BPMN error, incident, compensation, idempotency key, fingerprint, outbox, relay. If one of those is fuzzy, the module that defined it is in the syllabus.

## Run the four cases

From the repository root, with the Compose stack up and Camunda healthy:

```bash
python3 scripts/demo-outcomes.py
```

The script puts the seed back, cancels anything still running, runs the four orders in the README, checks the end events, and puts the broker clock back. Order references change every run. The end events and the balances do not.

The seed, before the script's first order: `dist-001` has `100000.0000` NGN available and `0` held. `SAE-15W40` / `BATCH-2026-001` has quantity `1000`. `GREASE-LI` / `BATCH-2026-002` has quantity `500` and stays there, because none of the four orders use it.

| # | Idempotency-Key | Amount | Qty | End event | Rows and events |
|---|---|---|---|---|---|
| 1 | `demo-insufficient-funds` | 200000.00 | 1 | `End_Rejected_InsufficientFunds` | No hold, no stock, no outbox row. `HoldFundsWorker` throws `INSUFFICIENT_FUNDS`. |
| 2 | `demo-out-of-stock` | 1000.00 | 5000 | `End_Rejected_OutOfStock` | A hold, then compensation. Events `DistributorBalanceHeld` and `FundsReleased`. |
| 3 | `demo-happy-path` | 1000.00 | 5, then gate-out | `End_Dispatched` | Hold, stock reserved, then capture. Available becomes `99000.0000`. `SAE-15W40` becomes `995`. The stock reservation stays `RESERVED`. |
| 4 | `demo-timeout` | 2500.00 | 4, and no gate-out | `End_TimedOut` | Hold and stock, then both released. Available is still `99000.0000` because only the happy-path capture kept the money. |

After the script: held is `0.0000`, `GREASE-LI` is `500`.

The same key `demo-happy-path` sent again with the same body returns `202` and the same order reference. The same key with `quantity` `6` returns `422`. A request with no `Idempotency-Key` returns `400`.

## Where you look

| Question | Open |
|---|---|
| Where did the token stop? | Operate. The four pictures are in [Module 3](03-Saga-Orchestration.md). |
| What did the balance, the hold, and the journal do? | pgAdmin. The picture is in [Module 2](02-Transactional-Core.md). |
| Did a retry start a second process? | Swagger, [Module 4](04-API-Idempotency.md). |
| What was published, and when? | Kafka UI, [Module 5](05-Transactional-Outbox.md). |
| Can this be proved without Compose? | `./mvnw test`, [Module 6](06-Testing-Distributed-Systems.md). |
| Can I see the HTTP call and the worker as spans? | Grafana, [Module 7](07-Observability.md). |

The insufficient-funds order is the quiet one. The worker reports a business error before `WorkflowActions` appends an event, so Kafka and `funds_hold` have nothing for it. Operate shows a finished process on **Rejected: Insufficient Funds**. The process completed on a business ending. An incident is the other kind of stop, the one that waits for a person.

## Answer these without the notes

1. Why is the hold more than one REST update?
2. Which method runs the job type `hold-prepaid-balance`, and which method writes the outbox row in that same commit?
3. What does a second delivery of the same Zeebe job do to the balance?
4. What does `pmt-flow-events` contain for an order rejected for insufficient funds?

The answers, once you have tried:

1. The truck may leave hours later, and the process has to remember the wait across a restart. Each step is its own transaction.
2. `HoldFundsWorker.handle` calls `WorkflowActions.holdFunds`. That method calls `LedgerService.holdFunds` and, for a `FundsHeld` result, `OutboxService.append`.
3. `holdFunds` finds the existing row by job key and returns `FundsHeld` without a second insert.
4. Nothing. No hold was written, so no event was appended.

## Done when

You can give those four answers, and you can walk one happy-path order from the header `Idempotency-Key` to a `FundsCaptured` message on `pmt-flow-events`.

Previous: [Module 9](09-Containerization.md) · Syllabus: [Module 0](00-Course-Syllabus.md)

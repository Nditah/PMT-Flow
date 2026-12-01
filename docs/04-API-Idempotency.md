# Module 4 — API idempotency

You have a process that holds money and waits. This lesson is the HTTP call that starts it. A client will retry that call. The retry has to return the original order, and it has to start one process.

## Objective

Explain what two requests with the same `Idempotency-Key` do, including when they arrive at the same moment.

## Words

| Word | Meaning in this course |
|---|---|
| Idempotency-Key | A header the client chooses, up to 64 characters. It names one attempt to place one order. |
| Fingerprint | The SHA-256 hex of the body, fields joined in a fixed order: distributor, amount, currency, depot, sku, quantity. |
| Replay | Returning the order already stored for that key. |
| `202 Accepted` | The order was started, or the same body is being replayed. The body contains `orderReference` and `processInstanceKey`. |
| `422 Unprocessable Content` | The key was reused with a different body. |
| `400 Bad Request` | The header is missing, or the JSON fails validation. |
| `409 Conflict` | The key exists and the process key is not stored yet, or the row disappeared before the replay could read it. |

## The contract

`POST /api/v1/orders` requires `Idempotency-Key`.

| You send | Status | What you get back |
|---|---|---|
| A new key and a valid body | `202` | A new `orderReference` and a new process |
| The same key and the same body | `202` | The original order reference and process key |
| The same key and a different body | `422` | A problem detail. No second process. |
| No header, or a body that fails validation | `400` | A problem detail. No process. |
| The same key while the first request has not stored a process key | `409` | "Idempotency-Key is in progress" |

Swagger UI at <http://localhost:8080/swagger-ui.html> shows the same contract. **Try it out** on `POST /api/v1/orders` fills the happy-path example: `dist-001`, `1000.00` NGN, `APAPA`, `SAE-15W40`, quantity `5`. The header example is `demo-happy-path`. Use a fresh key when that one has already been spent. `POST /api/v1/gate-out` needs the `orderReference` from the `202`.

![Swagger UI for place order](images/swagger-place-order.png)

## Where it lives

Read `order/application/OrderService.java` and `order/application/OrderPlacement.java` side by side.

`OrderService.place` has no `@Transactional`. It calls `OrderPlacement.start`. When Postgres rejects a duplicate primary key (`23505`), Spring throws `DataIntegrityViolationException` as the transaction commits. `place` catches that and calls `replay`. The catch has to sit outside the transaction that rolled back. A catch inside `start` would still be in the transaction that failed.

`OrderPlacement.start` is the transaction. It does four things:

1. Computes the fingerprint.
2. If the key is already stored, returns that order through `toResponse`.
3. Inserts a new `idempotency_record` with `saveAndFlush`, `process_instance_key` still null, and an order reference `ORD-` plus eight hex characters.
4. Starts the process, then `attach` writes the process key onto the same row. Both the insert and the start commit together, or both roll back.

`toResponse` compares fingerprints. A difference throws `IdempotencyMismatchException`, and `ApiExceptionHandler` maps it to `422`. A matching fingerprint with a stored process key returns the original `202`. A matching fingerprint with a null process key throws `409`, because the row does not yet point at a process.

`replay` reads the row again. A missing row throws the same `409`. That happens when the request that won the insert then rolls back, and the request that lost the race goes looking for a row that is gone. The caller can send the same key again.

## Why the process start is inside the transaction

The insert and the call to Zeebe commit as one unit. A failure before commit removes the row, and the client can retry the same key. The Zeebe command is the last step before that commit. The process key is on the row when the commit succeeds.

## Exercise

Send the happy-path curl from the README twice with `Idempotency-Key: demo-happy-path` and the same body. Send it a third time with `quantity` set to `6`. Send it a fourth time with the header removed.

Then run `OrderServiceTest`.

## What you should find

The first two responses are `202` and the same `orderReference`. The third is `422`. The fourth is `400`.

`OrderServiceTest` checks the same contract without Zeebe. One key starts one process. Eight concurrent callers with that key still start one process. A different body throws `IdempotencyMismatchException`.

## Done when

You can say why `place` is outside the transaction and `start` is inside it. The duplicate-key error appears when the transaction commits, so the handler that turns it into a replay lives on `place`.

## Further reading

- [ADR-006](adr/006-idempotency-key.md)
- Migration `V3__idempotency_fingerprint.sql`

Previous: [Module 3](03-Saga-Orchestration.md) · Next: [Module 5 — The transactional outbox](05-Transactional-Outbox.md)

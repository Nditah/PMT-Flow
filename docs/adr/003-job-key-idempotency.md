# ADR-003 — The Zeebe job key is the idempotency key inside the ledger

## Status

Accepted

## Decision

`FundsHold` and `StockReservation` are unique on the Zeebe job key. A replay returns the original result and writes nothing new.

## Why

Zeebe delivers a job at least once. The worker cannot assume a previous attempt failed cleanly. The job key is stable across retries of the same job and different across jobs, which is the key we want.

## Consequences

Workers pass `job.getKey()` into the application service. They do not invent their own idempotency id. A compensation that runs twice is a no-op the second time.

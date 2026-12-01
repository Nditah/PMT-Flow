# ADR-002 — Pessimistic lock on the distributor row

## Status

Accepted

## Decision

`holdFunds` locks the distributor with `SELECT FOR UPDATE` before it checks the available balance.

## Why

The balance is a mutable column. Optimistic versioning also works, but a conflict then becomes a retry loop in the worker, and the interesting failure (insufficient funds) gets mixed up with the retryable one. The lock makes the second holder wait and then see the truth.

## Consequences

Hold latency is the lock wait. The row is one distributor, so contention is per distributor, not global. `LedgerServiceTest` covers the race with ten threads.

# ADR-006 — Idempotency-Key is stored with a fingerprint of the body

## Status

Accepted

## Decision

`POST /api/v1/orders` requires `Idempotency-Key`. The row stores a SHA-256 of the request. A replay with a different body is `422`. The insert and the process start commit together. A unique-key collision is handled outside that transaction and resolved by reading the winning row.

## Why

Clients retry. Two retries with the same payload must produce one process. Two requests that reuse a key for a different order must not silently return the first order.

## Consequences

`OrderService` is not `@Transactional`. `OrderPlacement` is. The process instance key is nullable until the start command returns, which is why migration V3 drops `NOT NULL`.

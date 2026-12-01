# ADR-007 — Domain events leave through an outbox

## Status

Accepted

## Decision

Workers do not publish to Kafka. `WorkflowActions` inserts an `outbox_event` row in the same transaction as the ledger or stock change. `OutboxRelay` publishes after commit. `OutboxService.append` requires an existing transaction (`MANDATORY`) and skips a duplicate `(aggregateId, eventType)`.

## Why

Publishing from the worker couples a broker outage to a money movement, and the other order loses events. The outbox makes "the money moved" and "the event exists" the same commit.

## Consequences

The Kafka value serializer is a string serializer, because the payload is already JSON. Consumers of `pmt-flow-events` must tolerate duplicates; the relay can send a row, crash, and send it again.

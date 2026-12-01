# ADR-005 — Gate-out and the timer share an event-based gateway

## Status

Accepted

## Decision

After haulage is assigned, the process waits on an event-based gateway. One branch is the `depot-gate-out` message. The other is a `PT2H` timer. The first to arrive wins and the other is cancelled.

## Why

The truck either leaves or it does not. Both cannot happen as a continuation. A parallel gateway would capture funds and compensate them. A receive task with an interrupting timer boundary is equivalent; the gateway makes the race obvious in the diagram.

## Consequences

The active element while waiting is `Gateway_WaitGateOut`, not the message catch event. Tests assert `isWaitingForMessage("depot-gate-out", orderReference)`.

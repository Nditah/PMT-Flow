# ADR-001 — One deployable, packages by feature

## Status

Accepted

## Decision

PMT-Flow is a modular monolith. Ledger, stock, orders, workflow, and the outbox live in one Spring Boot process, separated by package.

## Why

The consistency that matters is between a balance row and its outbox row. A network call between those two is a new failure mode, not a better design. Camunda already provides the process boundary. Splitting the workers into their own services can wait until a team owns one of them.

## Consequences

One database, one transaction boundary (`WorkflowActions`), one thing to deploy. A change to the ledger is a change to the same artifact as a change to a worker.

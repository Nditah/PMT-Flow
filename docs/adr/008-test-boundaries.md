# ADR-008 — Tests do not share the developer's Compose stack

## Status

Accepted

## Decision

Integration tests start Postgres with Testcontainers. Saga tests start a Camunda process-test runtime. The outbox relay is off. There is no test that sleeps against localhost:8080.

## Why

A test that needs a running Compose project fails on a clean machine and cannot move the clock. The process-test runtime can advance the gate-out timer by three hours in one call.

## Consequences

`./mvnw test` needs a running Docker daemon. The image build skips tests for that reason.

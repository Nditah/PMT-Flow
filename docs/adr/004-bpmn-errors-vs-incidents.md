# ADR-004 — Business rejections are BPMN errors; technical failures are incidents

## Status

Accepted

## Decision

`InsufficientFunds` and `StockUnavailable` are thrown as BPMN errors (`INSUFFICIENT_FUNDS`, `STOCK_UNAVAILABLE`). Any other exception fails the job and becomes an incident after retries.

## Why

A distributor without enough balance is an outcome of the process. A database outage is not. Modelling the outage as an end event hides it. An incident is visible in Operate and is the right place for a person to intervene.

## Consequences

The BPMN has explicit end events for the two business rejections and for the gate-out timeout. It has no "something broke" end event.

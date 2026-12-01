# Module 6 — Testing

You have seen the lock, the process, the idempotency key, and the outbox. This lesson is how those are proved without starting the Compose stack you use for Operate.

## Objective

Choose the smallest test that can still catch the bug you care about.

## Words

| Word | Meaning in this course |
|---|---|
| Slice | A Spring test that starts only one layer. `OrderApiTest` starts the web layer and replaces the services with fakes. |
| Testcontainers | A library that starts a real Postgres in Docker for the test JVM, then throws it away. |
| Process test | A test that deploys the real BPMN and runs the real workers on Camunda's test engine. |
| Scripted process | `ScriptedOrderProcess`, a fake `OrderProcess` that records `startOrder` calls in a list. `OrderServiceTest` uses it so the idempotency test does not need Zeebe. |

## The layout

| Class | What it starts | What it proves |
|---|---|---|
| `OrderApiTest` | Web slice, no database | Status codes and validation |
| `LedgerServiceTest` | Testcontainers Postgres | The lock, replay by job key, ten concurrent holds |
| `DistributorBalanceMappingTest` | The same Postgres | The balance columns map onto the entity |
| `WorkflowActionsTest` | The same Postgres | The outbox row is written with the domain change, and a replay does not write a second one |
| `OrderServiceTest` | The same Postgres, scripted process | One key starts one process, including under eight concurrent callers |
| `OrderToAuthorizeProcessTest` | Postgres plus the Camunda test runtime | Happy path, insufficient funds, stock compensation, and the gate-out timer |

`PostgresIntegrationTest` starts one Postgres container for the JVM. Before each test it clears the ledger, stock, outbox, and idempotency tables and puts the seed back: `dist-001` with 100,000 NGN, `SAE-15W40` quantity 1000, `GREASE-LI` quantity 500. `AppPostgresTest` is that base plus the scripted process, for tests that call `OrderService`.

The Compose Postgres on port 5432 is the database you browse in pgAdmin. The test database is a different container. A failure in `./mvnw test` does not mean your demo data was wiped.

## What the process test is allowed to do

`OrderToAuthorizeProcessTest` uses `@CamundaSpringProcessTest`. It deploys the real BPMN and runs the real workers. The outbox relay is off. Time is moved with `CamundaProcessTestContext.increaseTime(Duration.ofHours(3))`, so the two-hour timer fires during the test.

While the process waits, the assertion is `isWaitingForMessage("depot-gate-out", orderReference)`. The active element is the gateway `Gateway_WaitGateOut`. The message catch is subscribed. It is not the element the assertion should name.

The tests do not sleep against the Compose stack on your laptop.

## Exercise

Run `./mvnw test` with Docker running. Then, in `OrderServiceTest.clearStartedProcesses`, delete the `processes.clear()` line and run that class again. Put the line back when you have read the failure.

## What you should find

The full suite passes when Docker can start the Postgres and Camunda test runtime. With `clear()` removed, started orders accumulate in the singleton fake. A later test that expects exactly one start sees the orders from the previous test and fails.

## Done when

You can pick the class for three bugs: a missing `Idempotency-Key` (`OrderApiTest`), two holds of the full balance (`LedgerServiceTest`), and the gate-out timer (`OrderToAuthorizeProcessTest`).

## Further reading

- [ADR-008](adr/008-test-boundaries.md)

Previous: [Module 5](05-Transactional-Outbox.md) · Next: [Module 7 — Observability](07-Observability.md)

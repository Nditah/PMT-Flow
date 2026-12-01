# Orchestrating work with PMT-Flow

A course for a junior Java developer who can write a Spring Boot service and has not used a workflow engine. Each lesson is a reading of this repository. The words a lesson needs are defined in that lesson, then reused with the same meaning afterwards.

Run the app from the [README](../README.md) before Module 3. Modules 1 and 2 can be read against the source alone.

## What you will be able to do

- Explain why taking a prepaid payment for a truck that has not left yet is more than one database update.
- Read the order process and point at the Java class that performs each step.
- Show that a repeated step does not debit a distributor twice.
- Show that a message is sent to Kafka only after the database commit that made it true.

## What you need first

Java 25, and enough Spring Boot to follow dependency injection, `@Transactional`, and a JPA repository. Docker, so the tests and the local stack can start their databases. You do not need to have used Camunda, Kafka, or BPMN.

## How a lesson is shaped

Every lesson has the same parts:

1. **You are here.** What the previous lesson established.
2. **Words.** The terms this lesson introduces.
3. **The walk.** The classes and tables, in the order a request meets them.
4. **Exercise**, then **What you should find**, so you can check yourself.
5. **Done when.** The sentence you should be able to say before you continue.

The diagrams and the package tree are in the [README](../README.md). Decisions that are easy to argue with are in [adr](adr/).

## Modules

1. [Introduction](01-Introduction.md) — the business, the people, and which package owns which fact.
2. [Transactional core](02-Transactional-Core.md) — one balance, one lock, one journal row per change.
3. [Saga orchestration](03-Saga-Orchestration.md) — the process that orders those changes and undoes them.
4. [API idempotency](04-API-Idempotency.md) — the same HTTP request, sent twice, starts one process.
5. [Transactional outbox](05-Transactional-Outbox.md) — the event is written in the same commit as the balance.
6. [Testing](06-Testing-Distributed-Systems.md) — which test is allowed to start which piece of infrastructure.
7. [Observability](07-Observability.md) — logs, metrics, and traces for one order.
8. [Dependencies](08-Dependencies.md) — the libraries in the pom and the processes in Compose.
9. [Containerization](09-Containerization.md) — one command, and why Operate is on port 8088.
10. [Close the loop](10-Close-the-Loop.md) — all four outcomes, named from memory.

Finish Module 10. That is the end of the course.

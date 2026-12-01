# Module 9 — Containerization

You know which process each library talks to. This lesson is how those processes start, and why the URL in the browser is not the URL in the app container.

## Objective

Start the whole slice with one command, and explain why Operate is on port 8088.

## Words

| Word | Meaning in this course |
|---|---|
| Image | A built filesystem plus a start command. `postgres:18.6` is an image. The app image is built from the `Dockerfile`. |
| Container | A running image, with its own network name. Compose calls the app container `pmt-flow-app`. |
| Compose | `docker-compose.yml`. One file that starts the containers together and joins them to the network `pmt-network`. |
| Published port | `8088:8080` means "on your machine, port 8088 is the container's port 8080." |
| Healthcheck | A command Compose runs inside the container to decide if it is ready. Camunda's check is `GET /v2/topology`. |

## The image

The `Dockerfile` has two stages. The first compiles with Temurin 25 and Maven. The second copies the jar onto a Temurin 25 JRE and runs it. The image build skips tests, because the suite needs Docker-in-Docker to start Testcontainers. You run `./mvnw test` on the host, which is Module 6.

## One command

From the repository root, after `cp .env.example .env`:

```bash
docker compose up -d --build
```

That starts Postgres, pgAdmin, Kafka, Kafka UI, Camunda, Elasticsearch, Prometheus, Grafana, Tempo, the OpenTelemetry collector, and the app. Module 8 is the list of which of those the application calls.

Wait until `docker compose logs -f pmt-flow-app` prints `Started PmtFlowApplication` and `Deployed Processes: <order-to-authorize`. Flyway runs as the app starts. You do not run a separate migrate command.

pgAdmin is <http://localhost:5050> (`demo@pmtflow.dev` / `demo`). The server **PMT-Flow** uses the user and password from `.env`. Elasticsearch is on port 9200 because Camunda stores process history there. Operate is the page for that history. This file does not add an Elasticsearch browser.

Camunda's healthcheck calls `GET /v2/topology` on port 8080 inside the container. The Camunda image does not serve Spring's `/actuator/health`. A check against that path stays unhealthy.

`CAMUNDA_SYSTEM_CLOCKCONTROLLED=true` lets `PUT /v2/clock` move the engine clock, which is how the README demonstrates the two-hour timer. `POST /v2/clock/reset` puts the clock back. The flag belongs on this local demo.

## Two addresses for the same broker

Inside the Compose network the broker's REST API is `http://camunda:8080` and gRPC is `http://camunda:26500`. On your machine those are `http://localhost:8088` and `localhost:26500`, because Compose publishes container port 8080 as host port 8088. Port 8080 on the host is the Spring app.

`application.properties` contains the host addresses, so `./mvnw spring-boot:run` on your machine reaches Operate. `docker-compose.yml` overrides them for `pmt-flow-app` with the network names.

When the app on the host is pointed at port 8080, the Camunda client calls the Spring app and reports a malformed topology. Point it at 8088.

| You are | REST | gRPC |
|---|---|---|
| A browser, or the app on the host | <http://localhost:8088> | `localhost:26500` |
| `pmt-flow-app` in Compose | `http://camunda:8080` | `http://camunda:26500` |

Operate's login is `demo` / `demo`. The Zeebe REST API is left open so the Spring client can call it. That is a local demo setting.

## Exercise

Run `docker compose ps` and read the health of `pmt-camunda`. Open <http://localhost:8088/v2/topology>.

## What you should find

`pmt-camunda` is healthy. The topology JSON lists the partitions. Operate asks for `demo` / `demo`. The topology URL does not.

## Done when

You can say which URL the app uses from inside Compose (`http://camunda:8080`) and which URL you open in a browser (`http://localhost:8088`).

## Further reading

- [ADR-001](adr/001-modular-monolith.md) — why this is one deployable
- [Module 8](08-Dependencies.md) — the image tags and the jars

Previous: [Module 8](08-Dependencies.md) · Next: [Module 10 — Close the loop](10-Close-the-Loop.md)

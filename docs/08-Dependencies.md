# Module 8 — Dependencies

You have used the database, the broker, Camunda, and the dashboards. This lesson is the bill of materials: which jar talks to which of those processes, and which Compose services exist only so you can look.

## Objective

Open `pom.xml` and `docker-compose.yml` and match each library to the process it calls.

## Words

| Word | Meaning in this course |
|---|---|
| Parent POM | `spring-boot-starter-parent` `4.2.0`. It chooses the versions of Spring, Jackson, Flyway, the Postgres driver, Kafka, Micrometer, and Testcontainers. |
| BOM | The parent's list of approved versions. A dependency with no `<version>` takes its version from that list. |
| Coordinate | `groupId` plus `artifactId`. The three coordinates with a `<version>` in this file are the ones the BOM does not manage. |
| Scope `runtime` | The jar is on the classpath when the app runs, and the compiler does not need it. The Postgres driver is runtime. |
| Scope `test` | The jar is on the classpath only for `./mvnw test`. |
| `optional` | Dependents who depend on this project do not inherit the jar. `spring-boot-devtools` is optional. |

## Versions written out by hand

| Coordinate | Version | Why it is written out |
|---|---|---|
| `camunda.version` | `8.9.0` | `camunda-spring-boot-starter` and `camunda-process-test-spring` have to be the same line. |
| `springdoc-openapi-starter-webmvc-ui` | `3.2.1` | Swagger UI. The 3.x line is built for Spring Boot 4. |
| `resilience4j-spring-boot3` | `2.3.0` | The retry in `AssignHaulageWorker`. The published artifact id still says `spring-boot3`. |

`java.version` is `25`. The compiler and the Docker image both use that release. The Postgres driver has no `<version>` because the parent supplies it.

## The compile dependencies

The comment banners in `pom.xml` are the reading order.

| Banner | Artifacts | What calls them |
|---|---|---|
| Web | `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, `jackson-datatype-jsr310`, `springdoc-openapi-starter-webmvc-ui` | The two controllers, Bean Validation, `JacksonConfig`, Swagger at `/swagger-ui.html` |
| Persistence | `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `postgresql` | Repositories and migrations `V1` to `V3`, which run on startup |
| Messaging | `spring-boot-starter-kafka` | `OutboxRelay` only |
| Orchestration | `camunda-spring-boot-starter` | `@Deployment`, `@JobWorker`, the job client |
| Observability | `spring-boot-starter-actuator`, `micrometer-registry-prometheus`, `spring-boot-starter-opentelemetry` | `/actuator/prometheus` and the OTLP export from Module 7 |
| Resilience | `resilience4j-spring-boot3` | The three attempts in `AssignHaulageWorker` |
| Development | `spring-boot-devtools` | Restart while you run the app on the host. It is left out of a production package. |

`flyway-database-postgresql` sits beside the Flyway starter because current Flyway keeps each database's support in its own jar. `jackson-datatype-jsr310` is declared because `JacksonConfig` builds its own `ObjectMapper` and registers `JavaTimeModule`, so `Instant` values in the outbox JSON stay ISO-8601 strings.

## The test dependencies

Every test artifact is `<scope>test</scope>`. The `*-test` starters are the slices from Module 6. `OrderApiTest` never starts Postgres.

`spring-boot-testcontainers`, `testcontainers-junit-jupiter`, `testcontainers-postgresql`, and `testcontainers-kafka` start real databases for the suite. The class this code imports is `org.testcontainers.postgresql.PostgreSQLContainer`. `camunda-process-test-spring` is the in-process engine behind `@CamundaSpringProcessTest`. Those containers are not the Compose stack.

## The same stack, as processes

| Service | Image | The app calls it? |
|---|---|---|
| `postgres` | `postgres:18.6` | Yes. JDBC. |
| `pgadmin` | `dpage/pgadmin4:9.12` | No. Your browser, onto the same database. |
| `kafka` | `apache/kafka:4.4.0` | Yes. The Kafka starter, from the relay. |
| `kafka-ui` | `kafbat/kafka-ui:v1.5.1` | No. Your browser, onto the topic. |
| `camunda` | `camunda/camunda:8.9.30` | Yes. gRPC and REST, from the Camunda starter. |
| `elasticsearch` | `elasticsearch:9.2.1` | No. Camunda writes its history there. This pom has no Elasticsearch client. |
| `prometheus` | `prom/prometheus:v3.15.1` | It scrapes the app. The app serves the registry. |
| `grafana` | `grafana/grafana:13.2.3` | No. It reads Prometheus and Tempo. |
| `tempo` | `grafana/tempo:3.0.0` | It receives traces from the collector. |
| `otel-collector` | collector-contrib `0.165.0` | Yes. `management.opentelemetry.otlp.endpoint`. |
| `pmt-flow-app` | built from the `Dockerfile` | The process that loads every jar above. |

Stopping pgAdmin, Kafka UI, or Grafana leaves the ledger working. Stopping `postgres`, `kafka`, or `camunda` stops the order.

The Camunda image tag is `8.9.30`. The starter property is `8.9.0`. They are the same minor line. The starter is the client library. The image is the broker you run.

## Exercise

In `pom.xml`, list the three dependencies that contain a `<version>` element, and write one sentence on why the Postgres driver does not. In `docker-compose.yml`, name the service that has no matching `<dependency>` and name the product that writes to it.

## What you should find

Camunda, springdoc, and Resilience4j carry versions. The Postgres driver takes its version from the Spring Boot parent. The service with no client jar in this pom is `elasticsearch`. Camunda writes to it, and Operate reads it.

## Done when

You can point at `OutboxRelay` and name both `spring-boot-starter-kafka` and the `kafka` service, and you can point at `HoldFundsWorker` and name both `camunda-spring-boot-starter` and the `camunda` service.

## Further reading

- [Module 5](05-Transactional-Outbox.md) — the only Kafka producer
- [Module 6](06-Testing-Distributed-Systems.md) — why tests start their own Postgres
- [ADR-001](adr/001-modular-monolith.md)

Previous: [Module 7](07-Observability.md) · Next: [Module 9 — Containerization](09-Containerization.md)

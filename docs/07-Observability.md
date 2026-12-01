# Module 7 — Observability

The tests prove the rules. This lesson is how you look at one live order without attaching a debugger: a log line, a metric, and a trace.

## Objective

Find one order in the logs, on the Grafana dashboard, and in a trace.

## Words

| Word | Meaning in this course |
|---|---|
| Log | A line the process writes. The pattern includes a trace id in brackets when the line is inside a span. Empty brackets mean that line had no current span. |
| Metric | A number scraped over time. Request rate, a latency histogram, memory, uptime. |
| Trace | One recorded path through the process, made of spans. |
| Span | One timed piece of a trace, for example the HTTP handler or `worker.holdFunds`. |
| Actuator | Spring Boot's built-in HTTP endpoints for health and metrics. This app exposes `health`, `info`, `prometheus`, and `metrics`. |
| Prometheus | The process that scrapes `/actuator/prometheus` and stores the numbers. <http://localhost:9090> |
| Grafana | The page that draws those numbers, and also searches traces. <http://localhost:3000>. Anonymous admin is on. |
| Tempo | The store Grafana searches for traces. |
| OTLP | The protocol the app uses to send spans. The base URL is `management.opentelemetry.otlp.endpoint`. Boot adds `/v1/traces`. |
| Collector | `otel-collector`. It receives OTLP from the app and forwards traces to Tempo. |

`HoldFundsWorker` is annotated `@Observed(name = "worker.holdFunds")`, so a span wraps that method. `LedgerService.holdFunds` and `captureFunds` have their own observation names, `ledger.holdFunds` and `ledger.captureFunds`.

## Where to look

| Tool | URL | What you should see |
|---|---|---|
| Prometheus targets | <http://localhost:9090/targets> | Which scrape jobs are up |
| Grafana | <http://localhost:3000> | Folder **PMT-Flow**, dashboard **PMT-Flow** |
| Grafana Explore → Tempo | the same host | A trace whose name is the HTTP call `POST /api/v1/orders` |
| Operate | <http://localhost:8088/operate> | The token, and an incident when a step failed technically |

Grafana is provisioned from `grafana/provisioning`. The datasources are Prometheus and Tempo. The dashboard file is `grafana/provisioning/dashboards/json/pmt-flow.json`. You do not import it by hand.

Prometheus scrapes two app targets: `pmt-flow-app:8080` inside Compose, and `host.docker.internal:8080` for an app you started on the host. With the app running in Compose, both are up, because the container publishes port 8080. With the app only on the host, `pmt-flow-app` is down and `pmt-flow-host` is up. The collector is a third target, on port 8889.

`otel-config.yaml` is the collector. `tempo.yaml` is Tempo.

The dashboard after a few orders:

![Grafana dashboard](images/grafana-dashboard.png)

A trace for `POST /api/v1/orders`:

![Grafana trace](images/grafana-trace.png)

Prometheus with the app, the host alias, and the collector up:

![Prometheus targets](images/prometheus-targets.png)

## Why the worker span is its own trace

Place an order, then search Tempo for the service. The HTTP span ends when `202` is returned. Zeebe activates `hold-prepaid-balance` after that, on a different thread, with no HTTP request to attach to. `worker.holdFunds` is a second trace. Seeing both is the system working. The log pattern still prints the brackets on every line, which is how you know tracing is switched on even when a particular line has no span.

Postgres remains the record of the money. Operate, Grafana, and Prometheus are views of the process, the spans, and the counters.

## Exercise

Place one order. In Grafana Explore, open the HTTP trace, then find `worker.holdFunds`. Open <http://localhost:9090/targets> and say which app job is up.

## What you should find

Two traces. The HTTP one is named for `POST /api/v1/orders`. The worker one contains `worker.holdFunds`. With the app in Compose, `pmt-flow-app` and `pmt-flow-host` are both up. With the app only on the host, only `pmt-flow-host` is up.

## Done when

You can open one order in Operate, one trace in Grafana, and the matching target in Prometheus, and say which of those is the system of record. The system of record is Postgres.

## Further reading

- `docker-compose.yml` services `prometheus`, `grafana`, `tempo`, `otel-collector`
- [Module 8](08-Dependencies.md) — which library sends the spans

Previous: [Module 6](06-Testing-Distributed-Systems.md) · Next: [Module 8 — Dependencies](08-Dependencies.md)

# Module 5 — The transactional outbox

The ledger can change a balance, and the process can call the ledger. This lesson is how another system hears about that change. The hearing happens after the commit, from a row that was written in the commit.

## Objective

Point at the method that commits a balance change and its event together, and at the only class that publishes to Kafka.

## Words

| Word | Meaning in this course |
|---|---|
| Outbox | The table `outbox_event`. A row is a message that is true because the business transaction committed. |
| Append | Insert one outbox row. `OutboxService.append`. |
| Relay | `OutboxRelay`, the scheduled job that reads unpublished rows and sends them to Kafka. |
| `MANDATORY` | A transaction propagation. The method joins a transaction that already exists. Called with no transaction, it throws. |
| Topic | The Kafka log name. This application uses one topic, `pmt-flow-events`. |
| Aggregate id | The key of the message. Here it is the order reference. |

## The failure the outbox prevents

A worker can update the ledger and then crash before it publishes. The money has moved and no event exists. A worker can publish and then crash before the ledger commits. Consumers see a hold that the database refused. Writing the event in the same transaction as the balance means the event exists exactly when the balance change exists.

## The boundary

Read `workflow/application/WorkflowActions.java`. Each public method is `@Transactional`. It calls `LedgerService` or `StockService`. It calls `OutboxService.append` when that call actually changed something:

| Method | Appends when | Event type |
|---|---|---|
| `holdFunds` | The result is `FundsHeld` | `DistributorBalanceHeld` |
| `captureFunds` | The result is `FundsCaptured` | `FundsCaptured` |
| `releaseFunds` | The result is `FundsReleased` | `FundsReleased` |
| `reserveStock` | A batch was reserved | `StockReserved` |
| `releaseStock` | `StockService.releaseStock` returned true | `StockReleased` |

`InsufficientFunds` appends nothing. A replayed hold that returns the previous `FundsHeld` also appends nothing, because `append` returns immediately when a row with the same `(aggregateId, eventType)` already exists.

`OutboxService.append` is `@Transactional(propagation = MANDATORY)`. An outbox insert with no surrounding business transaction is a bug, and this propagation makes that bug throw. `WorkflowActionsTest` covers the hold-plus-event commit, the replay that does not write a second event, and the stock release that is idempotent.

## The relay

Read `outbox/relay/OutboxRelay.java`. Every second it loads up to 50 rows whose `published_at` is null, oldest first. For each row it sends the payload to `pmt-flow-events`, waits for the send, then sets `published_at`. A send failure stops the loop so a later event for another order is not published while an earlier one is stuck. The next tick tries again.

The payload column is already a JSON string. The Kafka value serializer is `StringSerializer`. A JSON serializer would encode that string a second time, and consumers would see a quoted string instead of an object.

`OutboxRelay` is the only class that calls `KafkaTemplate`. The workers do not. The relay is on unless `pmt.outbox.relay.enabled` is `false`. The tests set it to false so the suite does not need a broker.

The picture is one look at the topic. The message key is the order reference. The message value is the JSON from `outbox_event`. A new demo run prints new order references. The event type names stay the five in the table above.

![Kafka UI](images/kafka-ui-events.png)

## Exercise

After a gate-out, query `outbox_event` for that order reference. Then open the same topic in Kafka UI at <http://localhost:8085>.

## What you should find

`published_at` is set on `DistributorBalanceHeld`, `StockReserved`, and `FundsCaptured`. The insufficient-funds order has no rows. The out-of-stock order has `DistributorBalanceHeld` and `FundsReleased`. The timeout order also has `StockReserved` and `StockReleased`.

## Done when

You can name the only class that calls `KafkaTemplate` (`OutboxRelay`), and you can say why `append` uses `MANDATORY`.

## Further reading

- [ADR-007](adr/007-transactional-outbox.md)

Previous: [Module 4](04-API-Idempotency.md) · Next: [Module 6 — Testing](06-Testing-Distributed-Systems.md)

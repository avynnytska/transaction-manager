# Transaction Manager

Small REST API for managing tracked transactions. A transaction starts as `PENDING` and can be approved or declined once.

## Tech Stack

- Java 21
- Spring Boot
- Spring Web MVC
- Spring Data JPA
- Flyway
- H2 for the default local runtime
- PostgreSQL optional profile
- MapStruct
- Lombok
- Gradle
- JUnit 5, Mockito, MockMvc

## Running Locally

Run the application with the default in-memory H2 database:

```bash
./gradlew bootRun
```

Run tests:

```bash
./gradlew test
```

Run the full build:

```bash
./gradlew build
```

The default setup uses H2 in PostgreSQL compatibility mode to keep local review simple. Flyway migrations are still applied from `src/main/resources/db/migration`.

To run against PostgreSQL instead, start the database:

```bash
docker compose up -d
```

Then run the application with the `postgres` profile:

```bash
./gradlew bootRun --args='--spring.profiles.active=postgres'
```

The PostgreSQL connection is:

```text
jdbc:postgresql://localhost:5432/transaction_manager
username: transaction_manager
password: transaction_manager
```

## API

### Create Transaction

```bash
curl -i -X POST http://localhost:8080/transactions \
  -H 'Content-Type: application/json' \
  -d '{
    "saleAmount": 100.00,
    "commissionAmount": 10.00,
    "parts": [
      {
        "saleAmount": 60.00,
        "commissionAmount": 6.00
      },
      {
        "saleAmount": 40.00,
        "commissionAmount": 4.00
      }
    ]
  }'
```

Response:

```http
HTTP/1.1 201 Created
Location: /transactions/{id}
```

```json
{
  "id": "8d604eda-2023-41f5-be0e-779f49dd1fe6",
  "status": "PENDING",
  "saleAmount": 100.00,
  "commissionAmount": 10.00,
  "parts": [
    {
      "id": "4b2fa509-b67d-4f2e-ade2-cf2abf7c7d62",
      "saleAmount": 60.00,
      "commissionAmount": 6.00
    },
    {
      "id": "da9816c2-7718-41e0-a2d6-6d5e6726ac74",
      "saleAmount": 40.00,
      "commissionAmount": 4.00
    }
  ]
}
```

### Get Transaction

```bash
curl -i http://localhost:8080/transactions/{id}
```

### Approve Transaction

```bash
curl -i -X POST http://localhost:8080/transactions/{id}/approve
```

### Decline Transaction

```bash
curl -i -X POST http://localhost:8080/transactions/{id}/decline
```

Invalid repeated transitions return `409 Conflict`:

```json
{
  "status": 409,
  "code": "INVALID_STATE_TRANSITION",
  "message": "Transaction is already APPROVED"
}
```

## Validation

- A transaction must contain at least one part.
- Amounts must be positive.
- The sum of part `saleAmount` values must equal the transaction `saleAmount`.
- The sum of part `commissionAmount` values must equal the transaction `commissionAmount`.
- Monetary values use `BigDecimal` and are stored as `NUMERIC(19, 4)`.

## Concurrency

Approve and decline use an atomic conditional update:

```text
UPDATE transactions
SET status = ?, updated_at = ?
WHERE id = ? AND status = 'PENDING'
```

Only one concurrent request can change a transaction from `PENDING`. If another request tries to approve or decline the same transaction after the first one wins, the update affects zero rows and the API returns `409 Conflict`.

This is covered by `TransactionConcurrencyIntegrationTest`, which starts approve and decline requests concurrently and asserts that one succeeds while the other receives an invalid state transition error.

## Event Publishing

The application uses the Transactional Outbox pattern.

When a transaction is approved or declined, the service performs both actions in the same database transaction:

```text
1. Update transaction status
2. Insert PENDING outbox event
```

This avoids losing events when the database update succeeds but event publishing fails. If the transaction commits, the outbox record is durable and can be retried.

A scheduled outbox publisher reads `PENDING` events, publishes them through `OutboxMessagePublisher`, and updates the outbox row:

- success: mark as `PUBLISHED`;
- failure: increment `attempts` and store `lastError`;
- after three failed attempts: mark as `FAILED`.

The current `OutboxMessagePublisher` implementation logs events instead of sending them to a real broker. This keeps the take-home self-contained. A production version could replace it with Kafka, RabbitMQ, SNS/SQS, or another messaging adapter.

Delivery semantics are at-least-once. If publishing succeeds but the application fails before marking the event as `PUBLISHED`, the event may be published again. Consumers should therefore be idempotent and use the outbox event id for deduplication.

## Assumptions and Trade-offs

- H2 is the default runtime database to make the project easy to run without Docker.
- PostgreSQL configuration is provided as an optional profile because it is closer to a production relational setup.
- Outbox publishing is simulated with logging. The interface boundary is in place for a real broker.
- The outbox publisher intentionally keeps retry logic simple: fixed schedule, fixed max attempts, no exponential backoff, no dead-letter table.
- Concurrency is handled with a database-level conditional update rather than an in-memory lock.
- Transaction parts are persisted through the transaction aggregate using JPA cascade.

## AI Usage

AI was used as an engineering assistant to review requirements, compare design options, challenge implementation decisions, and support implementation and refactoring iterations.

What I used it for:

- analysing the key risks in the task: concurrent status updates and consistency between database changes and event publishing;
- comparing approaches for concurrency control, including optimistic locking, pessimistic locking, and an atomic conditional update;
- reasoning through event publishing failure scenarios and validating the Transactional Outbox approach.

Some examples of decisions I refined after AI-assisted review:

- I chose an atomic conditional update for status transitions instead of pessimistic locking, as it avoids holding explicit locks and keeps the state transition check and update in a single database operation;
- I considered Spring application events as an immediate after-commit trigger, but kept scheduled outbox polling as the primary publishing mechanism to keep the implementation simpler and the consistency guarantees explicit;
- I kept the outbox model generic enough to support aggregate and event types, but avoided a broader abstraction or registry because a single `OutboxAggregateType` enum was sufficient for this scope.

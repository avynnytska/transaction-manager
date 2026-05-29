# Transaction Manager

Small REST API for managing tracked transactions. A transaction starts as pending and can be approved or declined once.

## Tech Stack

- Java 21
- Spring Boot
- Spring Web MVC
- Spring Data JPA
- PostgreSQL
- Flyway
- JUnit 5
- Testcontainers

## Running Locally

Local run instructions will be completed once the database schema and Docker Compose setup are added.

Expected command:

```bash
./gradlew bootRun
```

## API

Planned endpoints:

```text
POST /transactions
POST /transactions/{id}/approve
POST /transactions/{id}/decline
GET  /transactions/{id}
```

Request and response examples will be added with the API implementation.

## Design Decisions

The service will use explicit transaction state transitions to ensure that a transaction can move only from `PENDING` to either `APPROVED` or `DECLINED`.

Monetary values will be represented with `BigDecimal`.

## Concurrency

Concurrent approve/decline requests will be handled with an atomic conditional update:

```text
UPDATE transactions
SET status = ?
WHERE id = ? AND status = 'PENDING'
```

Only one concurrent request can update the transaction. Later requests will receive a conflict response.

## Event Publishing

Approval and decline events will be persisted using the Transactional Outbox pattern. The transaction status update and outbox event insert will happen in the same database transaction.

Spring application events may be used as an after-commit trigger to process outbox records quickly, while a scheduled publisher will retry pending events.

## AI Usage

AI was used to analyse the task requirements, compare implementation options, and outline the project structure. The implementation will be reviewed and adjusted manually to keep it small, idiomatic, and aligned with Spring practices.

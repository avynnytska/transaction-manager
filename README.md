# Transaction Manager

Small REST API for managing tracked transactions. A transaction starts as pending and can be approved or declined once.

## Tech Stack

- Java 21
- Spring Boot
- Spring Web MVC
- Spring Data JPA
- H2 for the default local runtime
- PostgreSQL optional profile
- Flyway
- JUnit 5
- Testcontainers

## Running Locally

Run the application with the default in-memory H2 database:

```bash
./gradlew bootRun
```

Run tests:

```bash
./gradlew test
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

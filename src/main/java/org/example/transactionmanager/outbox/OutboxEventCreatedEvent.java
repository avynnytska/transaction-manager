package org.example.transactionmanager.outbox;

import java.util.UUID;

public record OutboxEventCreatedEvent(UUID outboxEventId) {
}

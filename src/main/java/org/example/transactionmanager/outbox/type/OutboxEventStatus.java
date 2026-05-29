package org.example.transactionmanager.outbox.type;

public enum OutboxEventStatus {
    PENDING,
    PUBLISHED,
    FAILED
}

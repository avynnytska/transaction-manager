package org.example.transactionmanager.outbox;

public interface OutboxMessagePublisher {

    void publish(OutboxEvent event);
}

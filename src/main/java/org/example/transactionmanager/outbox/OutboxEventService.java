package org.example.transactionmanager.outbox;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class OutboxEventService {

    public OutboxEvent createTransactionStatusChangedEvent(UUID transactionId, OutboxEventType eventType) {
        throw new UnsupportedOperationException("Outbox event creation is not implemented yet");
    }
}

package org.example.transactionmanager.outbox;

import org.springframework.stereotype.Component;

@Component
public class OutboxEventPublisher {

    public void publishPending() {
        throw new UnsupportedOperationException("Outbox publishing is not implemented yet");
    }
}

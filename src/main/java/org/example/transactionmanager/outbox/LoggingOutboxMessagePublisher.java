package org.example.transactionmanager.outbox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class LoggingOutboxMessagePublisher implements OutboxMessagePublisher {

    @Override
    public void publish(OutboxEvent event) {
        log.info(
                "Publishing outbox event id={}, aggregateType={}, aggregateId={}, eventType={}, payload={}",
                event.getId(),
                event.getAggregateType(),
                event.getAggregateId(),
                event.getEventType(),
                event.getPayload()
        );
    }
}

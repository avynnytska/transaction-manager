package org.example.transactionmanager.outbox;

import lombok.RequiredArgsConstructor;
import org.example.transactionmanager.outbox.type.OutboxEventStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "outbox.publisher",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class OutboxEventPublisher {

    private static final int MAX_ATTEMPTS = 3;

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxMessagePublisher outboxMessagePublisher;

    @Scheduled(
            fixedDelayString = "${outbox.publisher.fixed-delay:5000}",
            initialDelayString = "${outbox.publisher.initial-delay:5000}"
    )
    @Transactional
    public void publishPending() {
        List<OutboxEvent> pendingEvents = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(
                OutboxEventStatus.PENDING
        );

        pendingEvents.forEach(this::publish);
    }

    private void publish(OutboxEvent event) {
        try {
            outboxMessagePublisher.publish(event);
            event.markPublished();
        } catch (Exception exception) {
            event.recordFailure(exception.getMessage(), MAX_ATTEMPTS);
        }
    }
}

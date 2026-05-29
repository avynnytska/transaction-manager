package org.example.transactionmanager.outbox;

import org.example.transactionmanager.outbox.type.OutboxAggregateType;
import org.example.transactionmanager.outbox.type.OutboxEventStatus;
import org.example.transactionmanager.outbox.type.OutboxEventType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxEventPublisherTest {

    private static final UUID TRANSACTION_ID = UUID.fromString("8d604eda-2023-41f5-be0e-779f49dd1fe6");
    private static final String PAYLOAD = """
            {"transactionId":"%s","eventType":"TRANSACTION_APPROVED"}
            """.formatted(TRANSACTION_ID);
    private static final String FIRST_FAILURE = "first failure";
    private static final String SECOND_FAILURE = "second failure";
    private static final String THIRD_FAILURE = "third failure";
    private static final String BROKER_UNAVAILABLE = "broker unavailable";
    private static final int MAX_ATTEMPTS = 3;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private OutboxMessagePublisher outboxMessagePublisher;

    @InjectMocks
    private OutboxEventPublisher outboxEventPublisher;

    @Test
    void publishPendingMarksEventAsPublishedWhenPublishingSucceeds() {
        OutboxEvent event = pendingOutboxEvent();
        givenPendingEvents(event);

        outboxEventPublisher.publishPending();

        verify(outboxMessagePublisher).publish(event);
        assertPublished(event);
    }

    @Test
    void publishPendingRecordsFailureAndKeepsEventPendingBeforeMaxAttempts() {
        OutboxEvent event = pendingOutboxEvent();

        givenPendingEvents(event);
        doThrow(new RuntimeException(BROKER_UNAVAILABLE)).when(outboxMessagePublisher).publish(event);

        outboxEventPublisher.publishPending();

        assertPendingAfterFailure(event, 1, BROKER_UNAVAILABLE);
    }

    @Test
    void publishPendingMarksEventAsFailedWhenMaxAttemptsIsReached() {
        OutboxEvent event = pendingOutboxEvent();
        event.recordFailure(FIRST_FAILURE, MAX_ATTEMPTS);
        event.recordFailure(SECOND_FAILURE, MAX_ATTEMPTS);

        givenPendingEvents(event);
        doThrow(new RuntimeException(THIRD_FAILURE)).when(outboxMessagePublisher).publish(event);

        outboxEventPublisher.publishPending();

        assertFailed(event, THIRD_FAILURE);
    }

    private void givenPendingEvents(OutboxEvent event) {
        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxEventStatus.PENDING))
                .thenReturn(List.of(event));
    }

    private void assertPublished(OutboxEvent event) {
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getLastError()).isNull();
        assertThat(event.getAttempts()).isZero();
    }

    private void assertPendingAfterFailure(OutboxEvent event, int attempts, String lastError) {
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(event.getAttempts()).isEqualTo(attempts);
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getLastError()).isEqualTo(lastError);
    }

    private void assertFailed(OutboxEvent event, String lastError) {
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.FAILED);
        assertThat(event.getAttempts()).isEqualTo(MAX_ATTEMPTS);
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getLastError()).isEqualTo(lastError);
    }

    private OutboxEvent pendingOutboxEvent() {
        return OutboxEvent.createPending(
                TRANSACTION_ID,
                OutboxAggregateType.TRANSACTION,
                OutboxEventType.TRANSACTION_APPROVED,
                PAYLOAD
        );
    }
}

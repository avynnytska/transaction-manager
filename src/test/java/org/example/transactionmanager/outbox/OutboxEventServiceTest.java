package org.example.transactionmanager.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.transactionmanager.outbox.type.OutboxAggregateType;
import org.example.transactionmanager.outbox.type.OutboxEventStatus;
import org.example.transactionmanager.outbox.type.OutboxEventType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxEventServiceTest {

    private static final UUID TRANSACTION_ID = UUID.fromString("8d604eda-2023-41f5-be0e-779f49dd1fe6");

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createTransactionStatusChangedEventPersistsPendingOutboxEvent() {
        OutboxEventService outboxEventService = new OutboxEventService(outboxEventRepository, objectMapper);

        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent event = outboxEventService.createTransactionStatusChangedEvent(
                TRANSACTION_ID,
                OutboxEventType.TRANSACTION_APPROVED
        );

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(eventCaptor.capture());

        assertThat(event).isSameAs(eventCaptor.getValue());
        assertPendingTransactionApprovedEvent(event);
    }

    private void assertPendingTransactionApprovedEvent(OutboxEvent event) {
        assertThat(event.getId()).isNotNull();
        assertThat(event.getAggregateId()).isEqualTo(TRANSACTION_ID);
        assertThat(event.getAggregateType()).isEqualTo(OutboxAggregateType.TRANSACTION);
        assertThat(event.getEventType()).isEqualTo(OutboxEventType.TRANSACTION_APPROVED);
        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(event.getAttempts()).isZero();
        assertThat(event.getCreatedAt()).isNotNull();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getLastError()).isNull();
        assertThat(event.getPayload()).contains(
                "\"transactionId\":\"" + TRANSACTION_ID + "\"",
                "\"eventType\":\"TRANSACTION_APPROVED\""
        );
    }
}

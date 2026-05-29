package org.example.transactionmanager.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.example.transactionmanager.outbox.type.OutboxAggregateType;
import org.example.transactionmanager.outbox.type.OutboxEventType;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxEventService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxEvent createTransactionStatusChangedEvent(UUID transactionId, OutboxEventType eventType) {
        OutboxEvent event = OutboxEvent.createPending(
                transactionId,
                OutboxAggregateType.TRANSACTION,
                eventType,
                toPayload(transactionId, eventType)
        );

        return outboxEventRepository.save(event);
    }

    private String toPayload(UUID transactionId, OutboxEventType eventType) {
        try {
            return objectMapper.writeValueAsString(new TransactionStatusChangedPayload(transactionId, eventType));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize outbox event payload", exception);
        }
    }

    private record TransactionStatusChangedPayload(
            UUID transactionId,
            OutboxEventType eventType
    ) {
    }
}

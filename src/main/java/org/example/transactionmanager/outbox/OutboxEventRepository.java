package org.example.transactionmanager.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.example.transactionmanager.outbox.type.OutboxEventStatus;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    List<OutboxEvent> findByAggregateId(UUID aggregateId);

    List<OutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(OutboxEventStatus status);
}

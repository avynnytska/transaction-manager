package org.example.transactionmanager.repository;

import org.example.transactionmanager.domain.Transaction;
import org.example.transactionmanager.domain.TransactionStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    @EntityGraph(attributePaths = "parts")
    Optional<Transaction> findWithPartsById(UUID id);

    @Modifying
    @Query("""
            update Transaction t
            set t.status = :newStatus,
                t.updatedAt = :updatedAt
            where t.id = :id and t.status = :expectedStatus
            """)
    int updateStatus(
            @Param("id") UUID id,
            @Param("expectedStatus") TransactionStatus expectedStatus,
            @Param("newStatus") TransactionStatus newStatus,
            @Param("updatedAt") Instant updatedAt
    );
}

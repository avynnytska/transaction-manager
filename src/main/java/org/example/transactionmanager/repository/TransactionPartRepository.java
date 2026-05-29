package org.example.transactionmanager.repository;

import org.example.transactionmanager.domain.TransactionPart;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TransactionPartRepository extends JpaRepository<TransactionPart, UUID> {
}

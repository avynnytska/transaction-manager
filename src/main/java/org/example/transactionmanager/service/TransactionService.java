package org.example.transactionmanager.service;

import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.TransactionResponse;

import java.util.UUID;

public interface TransactionService {

    TransactionResponse create(CreateTransactionRequest request);

    TransactionResponse approve(UUID id);

    TransactionResponse decline(UUID id);

    TransactionResponse getById(UUID id);
}

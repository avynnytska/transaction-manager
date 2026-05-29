package org.example.transactionmanager.service;

import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TransactionServiceImpl implements TransactionService {

    @Override
    public TransactionResponse create(CreateTransactionRequest request) {
        throw new UnsupportedOperationException("Transaction creation is not implemented yet");
    }

    @Override
    public TransactionResponse approve(UUID id) {
        throw new UnsupportedOperationException("Transaction approval is not implemented yet");
    }

    @Override
    public TransactionResponse decline(UUID id) {
        throw new UnsupportedOperationException("Transaction decline is not implemented yet");
    }

    @Override
    public TransactionResponse getById(UUID id) {
        throw new UnsupportedOperationException("Transaction lookup is not implemented yet");
    }
}

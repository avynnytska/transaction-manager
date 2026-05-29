package org.example.transactionmanager.service;

import lombok.RequiredArgsConstructor;
import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.CreateTransactionPartRequest;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.example.transactionmanager.api.exception.InvalidStateTransitionException;
import org.example.transactionmanager.api.exception.InvalidTransactionTotalsException;
import org.example.transactionmanager.api.exception.TransactionNotFoundException;
import org.example.transactionmanager.api.mapper.TransactionMapper;
import org.example.transactionmanager.domain.Transaction;
import org.example.transactionmanager.domain.TransactionPart;
import org.example.transactionmanager.domain.TransactionStatus;
import org.example.transactionmanager.outbox.OutboxEventService;
import org.example.transactionmanager.outbox.type.OutboxEventType;
import org.example.transactionmanager.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final OutboxEventService outboxEventService;

    @Override
    @Transactional
    public TransactionResponse create(CreateTransactionRequest request) {
        validateTotals(request);

        List<TransactionPart> parts = request.parts().stream()
                .map(part -> TransactionPart.create(part.saleAmount(), part.commissionAmount()))
                .toList();

        Transaction transaction = Transaction.create(request.saleAmount(), request.commissionAmount(), parts);

        return transactionMapper.toResponse(transactionRepository.save(transaction));
    }

    @Override
    @Transactional
    public TransactionResponse approve(UUID id) {
        return transitionStatus(id, TransactionStatus.APPROVED);
    }

    @Override
    @Transactional
    public TransactionResponse decline(UUID id) {
        return transitionStatus(id, TransactionStatus.DECLINED);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getById(UUID id) {
        return transactionRepository.findWithPartsById(id)
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new TransactionNotFoundException(id));
    }

    private TransactionResponse transitionStatus(UUID id, TransactionStatus newStatus) {
        int updatedRows = transactionRepository.updateStatus(
                id,
                TransactionStatus.PENDING,
                newStatus,
                Instant.now()
        );

        if (updatedRows == 0) {
            handleFailedTransition(id);
        }

        outboxEventService.createTransactionStatusChangedEvent(id, toOutboxEventType(newStatus));

        return getById(id);
    }

    private OutboxEventType toOutboxEventType(TransactionStatus status) {
        return switch (status) {
            case APPROVED -> OutboxEventType.TRANSACTION_APPROVED;
            case DECLINED -> OutboxEventType.TRANSACTION_DECLINED;
            case PENDING -> throw new IllegalArgumentException("No outbox event type for PENDING status");
        };
    }

    private void handleFailedTransition(UUID id) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException(id));

        throw new InvalidStateTransitionException(
                "Transaction is already %s".formatted(transaction.getStatus())
        );
    }

    private void validateTotals(CreateTransactionRequest request) {
        validateTotal(
                request.saleAmount(),
                sumPartAmounts(request, CreateTransactionPartRequest::saleAmount),
                "Transaction sale amount must equal the sum of part sale amounts"
        );
        validateTotal(
                request.commissionAmount(),
                sumPartAmounts(request, CreateTransactionPartRequest::commissionAmount),
                "Transaction commission amount must equal the sum of part commission amounts"
        );
    }

    private BigDecimal sumPartAmounts(
            CreateTransactionRequest request,
            Function<CreateTransactionPartRequest, BigDecimal> amountExtractor
    ) {
        return request.parts().stream()
                .map(amountExtractor)
                .map(this::normalize)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void validateTotal(BigDecimal expected, BigDecimal actual, String errorMessage) {
        if (normalize(expected).compareTo(normalize(actual)) != 0) {
            throw new InvalidTransactionTotalsException(errorMessage);
        }
    }

    private BigDecimal normalize(BigDecimal amount) {
        return amount.stripTrailingZeros();
    }
}

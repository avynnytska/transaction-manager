package org.example.transactionmanager.service;

import lombok.RequiredArgsConstructor;
import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.CreateTransactionPartRequest;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.example.transactionmanager.api.exception.InvalidTransactionTotalsException;
import org.example.transactionmanager.api.exception.TransactionNotFoundException;
import org.example.transactionmanager.api.mapper.TransactionMapper;
import org.example.transactionmanager.domain.Transaction;
import org.example.transactionmanager.domain.TransactionPart;
import org.example.transactionmanager.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;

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
    public TransactionResponse approve(UUID id) {
        throw new UnsupportedOperationException("Transaction approval is not implemented yet");
    }

    @Override
    public TransactionResponse decline(UUID id) {
        throw new UnsupportedOperationException("Transaction decline is not implemented yet");
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getById(UUID id) {
        return transactionRepository.findWithPartsById(id)
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new TransactionNotFoundException(id));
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

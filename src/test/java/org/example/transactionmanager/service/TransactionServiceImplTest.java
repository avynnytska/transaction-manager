package org.example.transactionmanager.service;

import org.example.transactionmanager.api.dto.CreateTransactionPartRequest;
import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.example.transactionmanager.api.exception.InvalidTransactionTotalsException;
import org.example.transactionmanager.api.exception.TransactionNotFoundException;
import org.example.transactionmanager.api.mapper.TransactionMapper;
import org.example.transactionmanager.domain.Transaction;
import org.example.transactionmanager.domain.TransactionPart;
import org.example.transactionmanager.domain.TransactionStatus;
import org.example.transactionmanager.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

    private static final UUID TRANSACTION_ID = UUID.fromString("8d604eda-2023-41f5-be0e-779f49dd1fe6");
    private static final BigDecimal SALE_AMOUNT = new BigDecimal("100.00");
    private static final BigDecimal COMMISSION_AMOUNT = new BigDecimal("10.00");
    private static final BigDecimal FIRST_PART_SALE_AMOUNT = new BigDecimal("60.00");
    private static final BigDecimal FIRST_PART_COMMISSION_AMOUNT = new BigDecimal("6.00");
    private static final BigDecimal SECOND_PART_SALE_AMOUNT = new BigDecimal("40.00");
    private static final BigDecimal SECOND_PART_COMMISSION_AMOUNT = new BigDecimal("4.00");
    private static final BigDecimal MISMATCHED_PART_SALE_AMOUNT = new BigDecimal("50.00");
    private static final String SALE_TOTAL_MISMATCH_MESSAGE =
            "Transaction sale amount must equal the sum of part sale amounts";

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionMapper transactionMapper;

    @InjectMocks
    private TransactionServiceImpl transactionService;

    @Test
    void createPersistsPendingTransactionAndReturnsMappedResponse() {
        CreateTransactionRequest request = validCreateRequest();
        TransactionResponse expectedResponse = new TransactionResponse(
                TRANSACTION_ID,
                TransactionStatus.PENDING,
                request.saleAmount(),
                request.commissionAmount(),
                List.of()
        );

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionMapper.toResponse(any(Transaction.class)))
                .thenReturn(expectedResponse);

        TransactionResponse response = transactionService.create(request);

        assertThat(response).isSameAs(expectedResponse);

        ArgumentCaptor<Transaction> transactionCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(transactionCaptor.capture());
        Transaction savedTransaction = transactionCaptor.getValue();

        assertCreatedTransaction(savedTransaction);
        verify(transactionMapper).toResponse(savedTransaction);
    }

    @Test
    void createRejectsMismatchedTotals() {
        CreateTransactionRequest request = new CreateTransactionRequest(
                SALE_AMOUNT,
                COMMISSION_AMOUNT,
                List.of(new CreateTransactionPartRequest(MISMATCHED_PART_SALE_AMOUNT, COMMISSION_AMOUNT))
        );

        assertThatThrownBy(() -> transactionService.create(request))
                .isInstanceOf(InvalidTransactionTotalsException.class)
                .hasMessage(SALE_TOTAL_MISMATCH_MESSAGE);

        verify(transactionRepository, never()).save(any());
        verifyNoInteractions(transactionMapper);
    }

    @Test
    void getByIdReturnsMappedTransaction() {
        Transaction transaction = transaction();
        TransactionResponse expectedResponse = new TransactionResponse(
                TRANSACTION_ID,
                TransactionStatus.PENDING,
                SALE_AMOUNT,
                COMMISSION_AMOUNT,
                List.of()
        );

        when(transactionRepository.findWithPartsById(TRANSACTION_ID)).thenReturn(Optional.of(transaction));
        when(transactionMapper.toResponse(transaction)).thenReturn(expectedResponse);

        TransactionResponse response = transactionService.getById(TRANSACTION_ID);

        assertThat(response).isSameAs(expectedResponse);
        verify(transactionRepository).findWithPartsById(TRANSACTION_ID);
        verify(transactionMapper).toResponse(transaction);
    }

    @Test
    void getByIdThrowsWhenTransactionDoesNotExist() {
        when(transactionRepository.findWithPartsById(TRANSACTION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getById(TRANSACTION_ID))
                .isInstanceOf(TransactionNotFoundException.class)
                .hasMessage("Transaction not found: " + TRANSACTION_ID);

        verify(transactionRepository).findWithPartsById(TRANSACTION_ID);
        verifyNoInteractions(transactionMapper);
    }

    private CreateTransactionRequest validCreateRequest() {
        return new CreateTransactionRequest(
                SALE_AMOUNT,
                COMMISSION_AMOUNT,
                List.of(
                        new CreateTransactionPartRequest(FIRST_PART_SALE_AMOUNT, FIRST_PART_COMMISSION_AMOUNT),
                        new CreateTransactionPartRequest(SECOND_PART_SALE_AMOUNT, SECOND_PART_COMMISSION_AMOUNT)
                )
        );
    }

    private Transaction transaction() {
        return Transaction.create(
                SALE_AMOUNT,
                COMMISSION_AMOUNT,
                List.of(
                        TransactionPart.create(FIRST_PART_SALE_AMOUNT, FIRST_PART_COMMISSION_AMOUNT),
                        TransactionPart.create(SECOND_PART_SALE_AMOUNT, SECOND_PART_COMMISSION_AMOUNT)
                )
        );
    }

    private void assertCreatedTransaction(Transaction transaction) {
        assertThat(transaction.getId()).isNotNull();
        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.PENDING);
        assertThat(transaction.getSaleAmount()).isEqualByComparingTo(SALE_AMOUNT);
        assertThat(transaction.getCommissionAmount()).isEqualByComparingTo(COMMISSION_AMOUNT);
        assertThat(transaction.getParts()).hasSize(2);
        assertThat(transaction.getParts())
                .allSatisfy(part -> assertCreatedTransactionPart(part, transaction));
    }

    private void assertCreatedTransactionPart(TransactionPart part, Transaction transaction) {
        assertThat(part.getId()).isNotNull();
        assertThat(part.getTransaction()).isSameAs(transaction);
    }
}

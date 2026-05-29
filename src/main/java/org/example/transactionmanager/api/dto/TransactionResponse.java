package org.example.transactionmanager.api.dto;

import org.example.transactionmanager.domain.TransactionStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        TransactionStatus status,
        BigDecimal saleAmount,
        BigDecimal commissionAmount,
        List<TransactionPartResponse> parts
) {
}

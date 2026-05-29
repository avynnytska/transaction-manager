package org.example.transactionmanager.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record TransactionPartResponse(
        UUID id,
        BigDecimal saleAmount,
        BigDecimal commissionAmount
) {
}

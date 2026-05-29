package org.example.transactionmanager.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateTransactionPartRequest(
        @NotNull @DecimalMin(value = "0.00", inclusive = false) BigDecimal saleAmount,
        @NotNull @DecimalMin(value = "0.00", inclusive = false) BigDecimal commissionAmount
) {
}

package org.example.transactionmanager.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record CreateTransactionRequest(
        @NotNull @DecimalMin(value = "0.00", inclusive = false) BigDecimal saleAmount,
        @NotNull @DecimalMin(value = "0.00", inclusive = false) BigDecimal commissionAmount,
        @Valid @NotEmpty List<CreateTransactionPartRequest> parts
) {
}

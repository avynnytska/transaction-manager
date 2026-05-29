package org.example.transactionmanager.api.exception;

import java.time.Instant;

public record HttpExceptionResponse(
        Instant timestamp,
        int status,
        String code,
        String message
) {
}

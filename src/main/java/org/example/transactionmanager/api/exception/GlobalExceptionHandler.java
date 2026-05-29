package org.example.transactionmanager.api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(TransactionNotFoundException.class)
    public ResponseEntity<HttpExceptionResponse> handleTransactionNotFound(TransactionNotFoundException exception) {
        return buildResponse(HttpStatus.NOT_FOUND, "TRANSACTION_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(InvalidStateTransitionException.class)
    public ResponseEntity<HttpExceptionResponse> handleInvalidStateTransition(InvalidStateTransitionException exception) {
        return buildResponse(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION", exception.getMessage());
    }

    @ExceptionHandler(InvalidTransactionTotalsException.class)
    public ResponseEntity<HttpExceptionResponse> handleInvalidTransactionTotals(InvalidTransactionTotalsException exception) {
        return buildResponse(HttpStatus.BAD_REQUEST, "INVALID_TRANSACTION_TOTALS", exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<HttpExceptionResponse> handleValidationException(MethodArgumentNotValidException exception) {
        return buildResponse(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed");
    }

    @ExceptionHandler(UnsupportedOperationException.class)
    public ResponseEntity<HttpExceptionResponse> handleUnsupportedOperation(UnsupportedOperationException exception) {
        return buildResponse(HttpStatus.NOT_IMPLEMENTED, "NOT_IMPLEMENTED", exception.getMessage());
    }

    private ResponseEntity<HttpExceptionResponse> buildResponse(HttpStatus status, String code, String message) {
        return ResponseEntity
                .status(status)
                .body(new HttpExceptionResponse(Instant.now(), status.value(), code, message));
    }
}

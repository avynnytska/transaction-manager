package org.example.transactionmanager.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.example.transactionmanager.service.TransactionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping
    public ResponseEntity<TransactionResponse> create(@Valid @RequestBody CreateTransactionRequest request) {
        TransactionResponse response = transactionService.create(request);

        return ResponseEntity
                .created(URI.create("/transactions/" + response.id()))
                .body(response);
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<TransactionResponse> approve(@PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.approve(id));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<TransactionResponse> decline(@PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.decline(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.getById(id));
    }
}

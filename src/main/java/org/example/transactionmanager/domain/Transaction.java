package org.example.transactionmanager.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "transactions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transaction {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal saleAmount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal commissionAmount;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "transaction", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TransactionPart> parts = new ArrayList<>();

    public static Transaction create(BigDecimal saleAmount, BigDecimal commissionAmount, List<TransactionPart> parts) {
        Transaction transaction = new Transaction();
        Instant now = Instant.now();

        transaction.id = UUID.randomUUID();
        transaction.status = TransactionStatus.PENDING;
        transaction.saleAmount = saleAmount;
        transaction.commissionAmount = commissionAmount;
        transaction.createdAt = now;
        transaction.updatedAt = now;

        parts.forEach(transaction::addPart);

        return transaction;
    }

    private void addPart(TransactionPart part) {
        part.assignTo(this);
        parts.add(part);
    }

    public List<TransactionPart> getParts() {
        return Collections.unmodifiableList(parts);
    }
}

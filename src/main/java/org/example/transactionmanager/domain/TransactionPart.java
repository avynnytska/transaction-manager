package org.example.transactionmanager.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "transaction_parts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransactionPart {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal saleAmount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal commissionAmount;

    public static TransactionPart create(BigDecimal saleAmount, BigDecimal commissionAmount) {
        TransactionPart part = new TransactionPart();
        part.id = UUID.randomUUID();
        part.saleAmount = saleAmount;
        part.commissionAmount = commissionAmount;
        return part;
    }

    void assignTo(Transaction transaction) {
        this.transaction = transaction;
    }
}

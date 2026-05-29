CREATE TABLE transactions
(
    id                UUID PRIMARY KEY,
    status            VARCHAR(20)    NOT NULL,
    sale_amount       NUMERIC(19, 4) NOT NULL,
    commission_amount NUMERIC(19, 4) NOT NULL,
    version           BIGINT         NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_transactions_status
        CHECK (status IN ('PENDING', 'APPROVED', 'DECLINED')),
    CONSTRAINT chk_transactions_sale_amount_positive
        CHECK (sale_amount > 0),
    CONSTRAINT chk_transactions_commission_amount_positive
        CHECK (commission_amount > 0)
);

CREATE TABLE transaction_parts
(
    id                UUID PRIMARY KEY,
    transaction_id    UUID           NOT NULL,
    sale_amount       NUMERIC(19, 4) NOT NULL,
    commission_amount NUMERIC(19, 4) NOT NULL,
    CONSTRAINT fk_transaction_parts_transaction
        FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT chk_transaction_parts_sale_amount_positive
        CHECK (sale_amount > 0),
    CONSTRAINT chk_transaction_parts_commission_amount_positive
        CHECK (commission_amount > 0)
);

CREATE INDEX idx_transaction_parts_transaction_id
    ON transaction_parts (transaction_id);

CREATE TABLE outbox_events
(
    id             UUID PRIMARY KEY,
    aggregate_id   UUID         NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        TEXT         NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    attempts       INTEGER      NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at   TIMESTAMP WITH TIME ZONE,
    last_error     TEXT,
    CONSTRAINT chk_outbox_events_event_type
        CHECK (event_type IN ('TRANSACTION_APPROVED', 'TRANSACTION_DECLINED')),
    CONSTRAINT chk_outbox_events_status
        CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED')),
    CONSTRAINT chk_outbox_events_attempts_non_negative
        CHECK (attempts >= 0)
);

CREATE INDEX idx_outbox_events_status_created_at
    ON outbox_events (status, created_at);

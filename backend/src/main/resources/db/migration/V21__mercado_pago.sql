ALTER TABLE users ADD COLUMN mp_customer_id VARCHAR(64);
ALTER TABLE users ADD CONSTRAINT uq_users_mp_customer UNIQUE (mp_customer_id);

CREATE TABLE saved_card (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    mp_card_id VARCHAR(64) NOT NULL UNIQUE,
    alias VARCHAR(255) NOT NULL,
    card_last_four VARCHAR(4) NOT NULL,
    card_brand VARCHAR(64) NOT NULL,
    payment_type_id VARCHAR(64),
    expiration_month INTEGER,
    expiration_year INTEGER,
    issuer_id VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE payment_session (
    id BIGSERIAL PRIMARY KEY,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    order_id BIGINT REFERENCES orders(id) ON DELETE CASCADE,
    purpose VARCHAR(32) NOT NULL,
    return_url VARCHAR(500) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

ALTER TABLE orders ALTER COLUMN payment_method_id DROP NOT NULL;
ALTER TABLE orders ADD COLUMN expires_at TIMESTAMP;

ALTER TABLE payment_transaction ADD COLUMN mp_order_id VARCHAR(64);
ALTER TABLE payment_transaction ADD COLUMN mp_payment_id VARCHAR(64);
ALTER TABLE payment_transaction ADD COLUMN mp_status VARCHAR(64);
ALTER TABLE payment_transaction ADD COLUMN mp_status_detail VARCHAR(128);
ALTER TABLE payment_transaction ADD COLUMN payment_method_id VARCHAR(64);
ALTER TABLE payment_transaction ADD COLUMN installments INTEGER;
ALTER TABLE payment_transaction ADD COLUMN idempotency_key VARCHAR(128);
ALTER TABLE payment_transaction ADD COLUMN mp_customer_id VARCHAR(64);
CREATE UNIQUE INDEX uq_payment_transaction_mp_order
    ON payment_transaction(mp_order_id)
    WHERE mp_order_id IS NOT NULL;

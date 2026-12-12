CREATE TABLE IF NOT EXISTS payments (
    order_id UUID PRIMARY KEY,
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PAID', 'DECLINED'))
);

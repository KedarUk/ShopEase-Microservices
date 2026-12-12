CREATE TABLE IF NOT EXISTS carts (customer_id UUID PRIMARY KEY);
CREATE TABLE IF NOT EXISTS cart_items (
    customer_id UUID NOT NULL REFERENCES carts(customer_id),
    product_id VARCHAR(40) NOT NULL,
    name VARCHAR(150) NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents > 0),
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 99),
    PRIMARY KEY (customer_id, product_id)
);
CREATE TABLE IF NOT EXISTS orders (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'DECLINED'))
);
CREATE INDEX IF NOT EXISTS orders_by_customer ON orders(customer_id, created_at);
CREATE TABLE IF NOT EXISTS order_items (
    order_id UUID NOT NULL REFERENCES orders(id),
    product_id VARCHAR(40) NOT NULL,
    name VARCHAR(150) NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents > 0),
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 99),
    PRIMARY KEY (order_id, product_id)
);

CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(40) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500) NOT NULL,
    category VARCHAR(50) NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents > 0)
);
INSERT INTO products (id, name, description, category, price_cents) VALUES
    ('travel-mug', 'Travel Mug', 'Insulated stainless steel mug with a leak-resistant lid.', 'Kitchen', 2400),
    ('canvas-tote', 'Canvas Tote', 'Heavyweight cotton tote with an interior pocket.', 'Accessories', 1800),
    ('desk-lamp', 'Desk Lamp', 'Adjustable task light with three brightness settings.', 'Home', 4900),
    ('daily-notebook', 'Daily Notebook', 'Hardcover notebook with 160 ruled pages.', 'Stationery', 1200)
ON CONFLICT DO NOTHING;

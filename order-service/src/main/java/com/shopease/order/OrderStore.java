package com.shopease.order;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class OrderStore {
    private static final String ITEM_COLUMNS = "SELECT product_id, name, price_cents, quantity FROM ";
    private final JdbcClient db;

    OrderStore(JdbcClient db) {
        this.db = db;
    }

    Cart cart(UUID customer) {
        var items = db.sql(ITEM_COLUMNS + "cart_items WHERE customer_id = ? ORDER BY product_id")
                .param(customer).query(Item.class).list();
        return new Cart(items, total(items));
    }

    @Transactional
    Cart put(UUID customer, ShopClients.Product product, int quantity) {
        lockCart(customer);
        int updated = db.sql("""
                UPDATE cart_items SET name = ?, price_cents = ?, quantity = ?
                WHERE customer_id = ? AND product_id = ?
                """).params(product.name(), product.priceCents(), quantity, customer, product.id()).update();
        if (updated == 0) {
            db.sql("INSERT INTO cart_items (customer_id, product_id, name, price_cents, quantity) VALUES (?, ?, ?, ?, ?)")
                    .params(customer, product.id(), product.name(), product.priceCents(), quantity).update();
        }
        return cart(customer);
    }

    @Transactional
    Cart remove(UUID customer, String id) {
        lockCart(customer);
        db.sql("DELETE FROM cart_items WHERE customer_id = ? AND product_id = ?").params(customer, id).update();
        return cart(customer);
    }

    @Transactional
    Order checkout(UUID customer) {
        lockCart(customer);
        if (cart(customer).items().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cart is empty");
        }
        UUID id = UUID.randomUUID();
        db.sql("INSERT INTO orders (id, customer_id, created_at, status) VALUES (?, ?, ?, 'PENDING_PAYMENT')")
                .params(id, customer, OffsetDateTime.now(ZoneOffset.UTC)).update();
        db.sql("""
                INSERT INTO order_items (order_id, product_id, name, price_cents, quantity)
                SELECT ?, product_id, name, price_cents, quantity FROM cart_items WHERE customer_id = ?
                """).params(id, customer).update();
        db.sql("DELETE FROM cart_items WHERE customer_id = ?").param(customer).update();
        LoggerFactory.getLogger(OrderStore.class).info("Created order {}", id);
        return order(customer, id);
    }

    List<Order> orders(UUID customer) {
        return db.sql("SELECT id, created_at, status FROM orders WHERE customer_id = ? ORDER BY created_at DESC, id")
                .param(customer).query(Header.class).list().stream().map(this::withItems).toList();
    }

    Order order(UUID customer, UUID id) {
        return db.sql("SELECT id, created_at, status FROM orders WHERE customer_id = ? AND id = ?")
                .params(customer, id).query(Header.class).optional().map(this::withItems)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    Order finish(UUID customer, UUID id, String status) {
        int changed = db.sql("UPDATE orders SET status = ? WHERE customer_id = ? AND id = ? AND status = 'PENDING_PAYMENT'")
                .params(status, customer, id).update();
        if (changed > 0) {
            LoggerFactory.getLogger(OrderStore.class).info("Order {} payment status is {}", id, status);
        }
        return order(customer, id);
    }

    private void lockCart(UUID customer) {
        db.sql("INSERT INTO carts (customer_id) VALUES (?) ON CONFLICT DO NOTHING").param(customer).update();
        db.sql("SELECT customer_id FROM carts WHERE customer_id = ? FOR UPDATE").param(customer).query(UUID.class).single();
    }

    private Order withItems(Header header) {
        var items = db.sql(ITEM_COLUMNS + "order_items WHERE order_id = ? ORDER BY product_id")
                .param(header.id()).query(Item.class).list();
        return new Order(header.id(), header.createdAt(), header.status(), items, total(items));
    }

    private static long total(List<Item> items) {
        return items.stream().mapToLong(item -> (long) item.priceCents() * item.quantity()).sum();
    }

    record Item(String productId, String name, int priceCents, int quantity) {}
    record Cart(List<Item> items, long totalCents) {}
    record Header(UUID id, OffsetDateTime createdAt, String status) {}
    record Order(UUID id, OffsetDateTime createdAt, String status, List<Item> items, long totalCents) {}
}

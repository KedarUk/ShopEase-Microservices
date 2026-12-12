package com.shopease.product;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products")
class ProductController {
    private static final String COLUMNS = "SELECT id, name, description, category, price_cents FROM products";
    private final JdbcClient db;

    ProductController(JdbcClient db) {
        this.db = db;
    }

    @GetMapping
    List<Product> search(@RequestParam(defaultValue = "") String q) {
        if (q.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search is limited to 100 characters");
        }
        return db.sql(COLUMNS + """
                 WHERE POSITION(:query IN LOWER(CONCAT(name, ' ', description, ' ', category))) > 0
                 ORDER BY name, id LIMIT 100
                """).param("query", q.strip().toLowerCase(Locale.ROOT)).query(Product.class).list();
    }

    @GetMapping("/{id}")
    Product find(@PathVariable String id) {
        return db.sql(COLUMNS + " WHERE id = ?").param(id).query(Product.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    record Product(String id, String name, String description, String category, int priceCents) {}
}

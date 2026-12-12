package com.shopease.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/payments")
class PaymentController {
    private final JdbcClient db;
    private final byte[] key;

    PaymentController(JdbcClient db, @Value("${shopease.payment-key}") String key) {
        if (key.isBlank()) {
            throw new IllegalArgumentException("SHOPEASE_PAYMENT_KEY is required");
        }
        this.db = db;
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    @PutMapping("/{orderId}")
    @Transactional
    Payment pay(@PathVariable UUID orderId,
                @RequestHeader(value = "X-ShopEase-Payment-Key", defaultValue = "") String provided,
                @Valid @RequestBody Request request) {
        if (!MessageDigest.isEqual(key, provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid service credentials");
        }
        String status = request.outcome() == Outcome.APPROVE ? "PAID" : "DECLINED";
        int created = db.sql("INSERT INTO payments (order_id, amount_cents, status) VALUES (?, ?, ?) ON CONFLICT DO NOTHING")
                .params(orderId, request.amountCents(), status).update();
        Payment payment = db.sql("SELECT order_id, amount_cents, status FROM payments WHERE order_id = ?")
                .param(orderId).query(Payment.class).single();
        if (payment.amountCents() != request.amountCents()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order amount differs from recorded payment");
        }
        if (created > 0) {
            LoggerFactory.getLogger(PaymentController.class).info("Recorded payment for order {} with status {}", orderId, status);
        }
        return payment;
    }

    enum Outcome { APPROVE, DECLINE }
    record Request(@NotNull @Positive Long amountCents, @NotNull Outcome outcome) {}
    record Payment(UUID orderId, long amountCents, String status) {}
}

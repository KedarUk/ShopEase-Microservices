package com.shopease.order;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@Component
class ShopClients {
    private final RestClient products;
    private final RestClient payments;

    ShopClients(RestClient.Builder builder,
                @Value("${shopease.product-url}") String productUrl,
                @Value("${shopease.payment-url}") String paymentUrl,
                @Value("${shopease.payment-key}") String key) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        products = builder.clone().requestFactory(factory).baseUrl(productUrl).build();
        payments = builder.clone().requestFactory(factory).baseUrl(paymentUrl)
                .defaultHeader("X-ShopEase-Payment-Key", key).build();
    }

    Product product(String id) {
        try {
            Product product = products.get().uri("/api/products/{id}", id).retrieve().body(Product.class);
            if (product != null && id.equals(product.id())) {
                return product;
            }
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        } catch (RestClientException ex) {
            throw unavailable("Product", ex);
        }
        throw unavailable("Product", null);
    }

    String pay(UUID orderId, long amountCents, OrderController.Outcome outcome) {
        try {
            Payment payment = payments.put().uri("/internal/payments/{id}", orderId)
                    .body(Map.of("amountCents", amountCents, "outcome", outcome))
                    .retrieve().body(Payment.class);
            if (payment != null && ("PAID".equals(payment.status()) || "DECLINED".equals(payment.status()))) {
                return payment.status();
            }
        } catch (RestClientException ex) {
            throw unavailable("Payment", ex);
        }
        throw unavailable("Payment", null);
    }

    private static ResponseStatusException unavailable(String service, Exception cause) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, service + " service unavailable", cause);
    }

    record Product(String id, String name, int priceCents) {}
    record Payment(String status) {}
}

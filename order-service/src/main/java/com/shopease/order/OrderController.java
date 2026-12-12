package com.shopease.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class OrderController {
    private final OrderStore store;
    private final ShopClients clients;

    OrderController(OrderStore store, ShopClients clients) {
        this.store = store;
        this.clients = clients;
    }

    @GetMapping("/cart")
    OrderStore.Cart cart(@AuthenticationPrincipal Jwt jwt) {
        return store.cart(customer(jwt));
    }

    @PutMapping("/cart/items/{id}")
    OrderStore.Cart update(@AuthenticationPrincipal Jwt jwt,
                           @PathVariable @Pattern(regexp = "[a-z0-9-]{1,40}") String id,
                           @Valid @RequestBody Quantity input) {
        return store.put(customer(jwt), clients.product(id), input.quantity());
    }

    @DeleteMapping("/cart/items/{id}")
    OrderStore.Cart remove(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return store.remove(customer(jwt), id);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderStore.Order checkout(@AuthenticationPrincipal Jwt jwt) {
        return store.checkout(customer(jwt));
    }

    @GetMapping("/orders")
    List<OrderStore.Order> orders(@AuthenticationPrincipal Jwt jwt) {
        return store.orders(customer(jwt));
    }

    @GetMapping("/orders/{id}")
    OrderStore.Order order(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return store.order(customer(jwt), id);
    }

    @PutMapping("/orders/{id}/payment")
    OrderStore.Order pay(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                         @Valid @RequestBody PaymentInput input) {
        UUID customer = customer(jwt);
        OrderStore.Order order = store.order(customer, id);
        if (!order.status().equals("PENDING_PAYMENT")) {
            return order;
        }
        return store.finish(customer, id, clients.pay(id, order.totalCents(), input.outcome()));
    }

    private static UUID customer(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    record Quantity(@NotNull @Min(1) @Max(99) Integer quantity) {}
    record PaymentInput(@NotNull Outcome outcome) {}
    enum Outcome { APPROVE, DECLINE }
}

package com.shopease.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderIntegrationTest {
    @Autowired MockMvc http;

    @Autowired ObjectMapper json;
    @org.springframework.test.context.bean.override.mockito.MockitoBean ShopClients clients;

    @Test
    void checksOutTracksAndIsolatesOrdersByCustomer() throws Exception {
        String customer = java.util.UUID.randomUUID().toString();
        var owner = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .jwt().jwt(jwt -> jwt.subject(customer));
        org.mockito.Mockito.when(clients.product("mug")).thenReturn(new ShopClients.Product("mug", "Mug", 2400));

        http.perform(get("/api/cart")).andExpect(status().isUnauthorized());
        http.perform(post("/api/orders").with(owner)).andExpect(status().isConflict());
        http.perform(put("/api/cart/items/mug").with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCents").value(4800));

        var checkout = http.perform(post("/api/orders").with(owner))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andReturn();
        String id = json.readTree(checkout.getResponse().getContentAsString()).get("id").asText();

        http.perform(get("/api/cart").with(owner)).andExpect(jsonPath("$.items.length()").value(0));
        var stranger = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .jwt().jwt(jwt -> jwt.subject(java.util.UUID.randomUUID().toString()));
        http.perform(get("/api/orders/" + id).with(stranger)).andExpect(status().isNotFound());

        org.mockito.Mockito.when(clients.pay(java.util.UUID.fromString(id), 4800, OrderController.Outcome.APPROVE))
                .thenReturn("PAID");
        http.perform(put("/api/orders/" + id + "/payment").with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
        http.perform(get("/api/orders").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PAID"));
    }

}

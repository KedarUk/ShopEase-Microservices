package com.shopease.payment;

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
class PaymentIntegrationTest {
    @Autowired MockMvc http;

    @Test
    void requiresServiceKeyAndReplaysFirstResult() throws Exception {
        String path = "/internal/payments/" + java.util.UUID.randomUUID();
        String request = """
                {"amountCents":4800,"outcome":"APPROVE"}
                """;
        http.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isUnauthorized());
        http.perform(payment(path, request)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        http.perform(payment(path, request.replace("APPROVE", "DECLINE"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        http.perform(payment(path, request.replace("4800", "1"))).andExpect(status().isConflict());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder payment(String path, String body) {
        return put(path).header("X-ShopEase-Payment-Key", "integration-test-payment-key")
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

}

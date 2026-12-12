package com.shopease.user;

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
class AuthIntegrationTest {
    @Autowired MockMvc http;

    @Autowired ObjectMapper json;
    @Autowired org.springframework.security.oauth2.jwt.JwtDecoder decoder;

    @Test
    void registersLogsInAndRejectsDuplicates() throws Exception {
        String details = """
                {"email":"Alice@example.com","password":"correct local password"}
                """;
        var registration = http.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(details))
                .andExpect(status().isCreated()).andReturn();
        String token = json.readTree(registration.getResponse().getContentAsString()).get("token").asText();
        java.util.UUID.fromString(decoder.decode(token).getSubject());

        http.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(details.replace("Alice", "alice")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
        http.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(details.replace("correct", "incorrect")))
                .andExpect(status().isUnauthorized());
        http.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(details))
                .andExpect(status().isConflict());
    }

}

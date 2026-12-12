package com.shopease.user;

import com.shopease.common.JwtSecurity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final JdbcClient db;
    private final BCryptPasswordEncoder passwords;
    private final JwtEncoder tokens;
    private final String missingUserHash;

    AuthController(JdbcClient db, BCryptPasswordEncoder passwords, JwtEncoder tokens) {
        this.db = db;
        this.passwords = passwords;
        this.tokens = tokens;
        this.missingUserHash = passwords.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Token register(@Valid @RequestBody Credentials input) {
        validatePassword(input.password());
        UUID id = UUID.randomUUID();
        try {
            db.sql("INSERT INTO users (id, email, password_hash) VALUES (?, ?, ?)")
                    .params(id, normalize(input.email()), passwords.encode(input.password())).update();
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        LoggerFactory.getLogger(AuthController.class).info("Registered customer {}", id);
        return issueToken(id);
    }

    @PostMapping("/login")
    Token login(@Valid @RequestBody Credentials input) {
        validatePassword(input.password());
        var user = db.sql("SELECT id, password_hash FROM users WHERE email = ?")
                .param(normalize(input.email())).query(User.class).optional();
        String hash = user.map(User::passwordHash).orElse(missingUserHash);
        if (!passwords.matches(input.password(), hash) || user.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        return issueToken(user.orElseThrow().id());
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static void validatePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }
    }

    private Token issueToken(UUID id) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtSecurity.ISSUER)
                .subject(id.toString()).issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        return new Token(tokens.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue(), 3600);
    }

    record Credentials(@NotBlank @Email @Size(max = 254) String email,
                       @NotBlank @Size(min = 8, max = 72) String password) {}
    record User(UUID id, String passwordHash) {}
    record Token(String token, int expiresIn) {}
}

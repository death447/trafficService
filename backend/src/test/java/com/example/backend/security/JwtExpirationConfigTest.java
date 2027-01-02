package com.example.backend.security;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class JwtExpirationConfigTest {

    @Test
    void loginTokenLastsSevenDays() {
        try (InputStream in = getClass().getResourceAsStream("/application.yml")) {
            assertNotNull(in);
            Map<String, Object> root = new Yaml().load(in);
            @SuppressWarnings("unchecked")
            Map<String, Object> app = (Map<String, Object>) root.get("app");
            @SuppressWarnings("unchecked")
            Map<String, Object> jwt = (Map<String, Object>) app.get("jwt");
            Number expirationMs = (Number) jwt.get("expiration-ms");
            assertEquals(604800000L, expirationMs.longValue());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

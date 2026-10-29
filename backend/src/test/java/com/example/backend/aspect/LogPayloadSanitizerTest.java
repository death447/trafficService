package com.example.backend.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LogPayloadSanitizerTest {

    private final LogPayloadSanitizer sanitizer = new LogPayloadSanitizer(new ObjectMapper());

    @Test
    void masksPasswordInFlatPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", "admin");
        payload.put("password", "123456");

        String json = sanitizer.sanitize(payload, 8000);

        assertFalse(json.contains("123456"));
        assertTrue(json.contains("\"password\":\"***\""));
        assertTrue(json.contains("admin"));
    }

    @Test
    void masksNestedTokenAndCredential() {
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("accessToken", "abc-token");
        nested.put("clientSecret", "s3cr3t");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("meta", nested);
        payload.put("items", java.util.List.of(Map.of("pwd", "p@ss")));

        String json = sanitizer.sanitize(payload, 8000);

        assertFalse(json.contains("abc-token"));
        assertFalse(json.contains("s3cr3t"));
        assertFalse(json.contains("p@ss"));
        assertEquals(3, json.split("\"\\*\\*\\*\"", -1).length - 1);
    }

    @Test
    void keepsNonSensitiveFieldNames() {
        Map<String, Object> payload = Map.of("username", "admin", "plateNo", "粤B12345");

        String json = sanitizer.sanitize(payload, 8000);

        assertTrue(json.contains("粤B12345"));
        assertFalse(json.contains("***"));
    }

    @Test
    void truncatesLongText() {
        String truncated = LogPayloadSanitizer.truncate("abcdef", 3);

        assertEquals("abc...(truncated)", truncated);
        assertEquals("abc", LogPayloadSanitizer.truncate("abc", 3));
        assertNull(LogPayloadSanitizer.truncate(null, 3));
    }

    @Test
    void sanitizeTruncatesSerializedValue() {
        String json = sanitizer.sanitize("x".repeat(200), 20);

        assertTrue(json.endsWith("...(truncated)"));
        assertEquals(20 + "...(truncated)".length(), json.length());
    }

    @Test
    void multipartFileKeepsOnlyMeta() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "证据照片.jpg", "image/jpeg", new byte[]{1, 2, 3});

        String json = sanitizer.sanitize(sanitizer.toLoggable(file), 8000);

        assertTrue(json.contains("证据照片.jpg"));
        assertTrue(json.contains("\"size\":3"));
        assertFalse(json.contains("[binary]"));
    }

    @Test
    void byteArrayBecomesPlaceholder() {
        assertEquals("[binary]", sanitizer.toLoggable(new byte[]{9, 9}));
    }

    @Test
    void unserializableValueDoesNotThrow() {
        Object boom = new Object() {
            @SuppressWarnings("unused")
            public String getValue() {
                throw new IllegalStateException("boom");
            }
        };

        assertEquals(LogPayloadSanitizer.UNSERIALIZABLE, sanitizer.sanitize(boom, 8000));
    }

    @Test
    void servletAndBindingResultAreIgnored() {
        assertTrue(LogPayloadSanitizer.isIgnored(new org.springframework.mock.web.MockHttpServletRequest()));
        assertTrue(LogPayloadSanitizer.isIgnored(new org.springframework.mock.web.MockHttpServletResponse()));
        assertFalse(LogPayloadSanitizer.isIgnored("普通参数"));
    }
}

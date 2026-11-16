package com.example.backend.dingtalk;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DingTalkJsapiSignTest {

    @Test
    void sign_matchesKnownVector() {
        // 用固定 ticket/nonce/timestamp/url 计算一次，断言结果稳定
        String s = DingTalkJsapiSign.sign("ticket", "nonce", "1234567890", "https://example.com/h5/");
        assertNotNull(s);
        assertEquals(64, s.length()); // sha256 hex
        assertEquals(s, DingTalkJsapiSign.sign("ticket", "nonce", "1234567890", "https://example.com/h5/"));
    }

    @Test
    void stripHash_forSignUrl() {
        assertEquals("https://example.com/h5/",
                DingTalkJsapiSign.normalizeUrl("https://example.com/h5/#/pages/login/index"));
    }
}

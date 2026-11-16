package com.example.backend.dingtalk;

import com.example.backend.config.DingTalkProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 * 钉钉旧版 OAPI 客户端：access_token / userid / jsapi_ticket，带短时内存缓存。
 */
@Component
public class DingTalkClient {

    private static final String BASE = "https://oapi.dingtalk.com";
    private static final Duration EARLY_REFRESH = Duration.ofMinutes(5);

    private final DingTalkProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private final Object tokenLock = new Object();
    private final Object ticketLock = new Object();

    private volatile String cachedAccessToken;
    private volatile Instant accessTokenExpiresAt = Instant.EPOCH;

    private volatile String cachedJsapiTicket;
    private volatile Instant jsapiTicketExpiresAt = Instant.EPOCH;

    public DingTalkClient(DingTalkProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public String getAccessToken() {
        Instant now = Instant.now();
        if (cachedAccessToken != null && now.isBefore(accessTokenExpiresAt)) {
            return cachedAccessToken;
        }
        synchronized (tokenLock) {
            now = Instant.now();
            if (cachedAccessToken != null && now.isBefore(accessTokenExpiresAt)) {
                return cachedAccessToken;
            }
            requireCredentials();
            String url = BASE + "/gettoken?appkey=" + encode(properties.getAppKey())
                    + "&appsecret=" + encode(properties.getAppSecret());
            JsonNode body = getJson(url);
            assertOk(body, "gettoken");
            String token = textRequired(body, "access_token");
            long expiresIn = body.path("expires_in").asLong(7200);
            cachedAccessToken = token;
            accessTokenExpiresAt = Instant.now().plusSeconds(expiresIn).minus(EARLY_REFRESH);
            return token;
        }
    }

    public String getUserIdByAuthCode(String authCode) {
        if (authCode == null || authCode.isBlank()) {
            throw new IllegalArgumentException("钉钉 authCode 不能为空");
        }
        String accessToken = getAccessToken();
        try {
            String url = BASE + "/topapi/v2/user/getuserinfo?access_token=" + encode(accessToken);
            String jsonBody = "{\"code\":\"" + escapeJson(authCode) + "\"}";
            JsonNode body = postJson(url, jsonBody);
            assertOk(body, "topapi/v2/user/getuserinfo");
            String userid = body.path("result").path("userid").asText(null);
            if (userid == null || userid.isBlank()) {
                throw new IllegalStateException("钉钉 getuserinfo 未返回 userid");
            }
            return userid;
        } catch (IllegalStateException primary) {
            // 旧接口回退
            String url = BASE + "/user/getuserinfo?access_token=" + encode(accessToken)
                    + "&code=" + encode(authCode);
            JsonNode body = getJson(url);
            assertOk(body, "user/getuserinfo");
            String userid = body.path("userid").asText(null);
            if (userid == null || userid.isBlank()) {
                throw new IllegalStateException("钉钉 getuserinfo 未返回 userid: " + primary.getMessage(), primary);
            }
            return userid;
        }
    }

    public String getJsapiTicket() {
        Instant now = Instant.now();
        if (cachedJsapiTicket != null && now.isBefore(jsapiTicketExpiresAt)) {
            return cachedJsapiTicket;
        }
        synchronized (ticketLock) {
            now = Instant.now();
            if (cachedJsapiTicket != null && now.isBefore(jsapiTicketExpiresAt)) {
                return cachedJsapiTicket;
            }
            String accessToken = getAccessToken();
            String url = BASE + "/get_jsapi_ticket?access_token=" + encode(accessToken);
            JsonNode body = getJson(url);
            assertOk(body, "get_jsapi_ticket");
            String ticket = textRequired(body, "ticket");
            long expiresIn = body.path("expires_in").asLong(7200);
            cachedJsapiTicket = ticket;
            jsapiTicketExpiresAt = Instant.now().plusSeconds(expiresIn).minus(EARLY_REFRESH);
            return ticket;
        }
    }

    private void requireCredentials() {
        if (isBlank(properties.getAppKey()) || isBlank(properties.getAppSecret())) {
            throw new IllegalStateException(
                    "钉钉已启用但缺少 app.dingtalk.app-key / app.dingtalk.app-secret 配置");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private JsonNode getJson(String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        return send(request);
    }

    private JsonNode postJson(String url, String jsonBody) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();
        return send(request);
    }

    private JsonNode send(HttpRequest request) {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("钉钉 OAPI HTTP " + response.statusCode() + ": " + response.body());
            }
            return objectMapper.readTree(response.body());
        } catch (IOException e) {
            throw new IllegalStateException("钉钉 OAPI 请求失败: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("钉钉 OAPI 请求被中断", e);
        }
    }

    private static void assertOk(JsonNode body, String api) {
        int errcode = body.path("errcode").asInt(0);
        if (errcode != 0) {
            throw new IllegalStateException("钉钉 " + api + " 失败 errcode=" + errcode
                    + " errmsg=" + body.path("errmsg").asText(""));
        }
    }

    private static String textRequired(JsonNode body, String field) {
        String value = body.path(field).asText(null);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("钉钉响应缺少字段: " + field);
        }
        return value;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}

package com.example.backend.dingtalk;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 钉钉 JSAPI 签名纯函数（SHA-256 hex）。
 */
public final class DingTalkJsapiSign {

    private DingTalkJsapiSign() {
    }

    /**
     * 去掉 URL 中 {@code #} 及之后的 hash 片段，供签名使用。
     */
    public static String normalizeUrl(String url) {
        if (url == null) {
            return null;
        }
        int hash = url.indexOf('#');
        return hash >= 0 ? url.substring(0, hash) : url;
    }

    /**
     * 按钉钉文档拼明文并做 SHA-256，返回小写 hex。
     * 明文：{@code jsapi_ticket=...&noncestr=...&timestamp=...&url=...}
     */
    public static String sign(String ticket, String nonceStr, String timeStamp, String url) {
        String normalized = normalizeUrl(url);
        String plain = "jsapi_ticket=" + ticket
                + "&noncestr=" + nonceStr
                + "&timestamp=" + timeStamp
                + "&url=" + normalized;
        return sha256Hex(plain);
    }

    private static String sha256Hex(String plain) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}

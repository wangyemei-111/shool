package com.mingyang.eval.common;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 轻量 token：HmacSHA256 签名 + 过期时间，避免为 MVP 引入完整 JWT 依赖。
 * payload: uid|username|role|classId|sid|exp，其中 sid 为当前会话标识，用于单设备登录校验。
 * 上线前务必替换 SECRET。
 */
public class JwtUtil {

    private static final String SECRET = "mingyang-eval-2026-please-change-this-secret";
    private static final long TTL = 12L * 3600 * 1000;

    public static String create(Long uid, String username, int role, Long classId, String sid) {
        long exp = System.currentTimeMillis() + TTL;
        String payload = uid + "|" + username + "|" + role + "|" + (classId == null ? "" : classId)
                + "|" + (sid == null ? "" : sid) + "|" + exp;
        String body = base64(payload.getBytes(StandardCharsets.UTF_8));
        return body + "." + sign(body);
    }

    /** 返回 [uid, username, role, classId, sid, exp]，校验失败返回 null */
    public static String[] parse(String token) {
        if (token == null || token.isEmpty()) return null;
        int i = token.lastIndexOf('.');
        if (i <= 0) return null;
        String body = token.substring(0, i);
        String sig = token.substring(i + 1);
        if (!sig.equals(sign(body))) return null;
        String payload;
        try {
            payload = new String(Base64.getUrlDecoder().decode(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
        String[] p = payload.split("\\|", -1);
        if (p.length != 6) return null;
        try {
            if (Long.parseLong(p[5]) < System.currentTimeMillis()) return null;
        } catch (NumberFormatException e) {
            return null;
        }
        return p;
    }

    private static String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return base64(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String base64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
package com.zxyf.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.config.JwtProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 轻量 HS256 JWT 工具。
 * header：{"alg":"HS256"}；payload：{"id":..,"username":"..","exp":..}；使用 HMAC-SHA256 签名。
 * 不依赖第三方 JWT 库，令牌格式与接口文档样例一致。
 */
@Slf4j
@Component
public class JwtUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String HEADER_JSON = "{\"alg\":\"HS256\"}";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final String HEADER_BASE64 =
            URL_ENCODER.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));

    private final ObjectMapper objectMapper;
    private final JwtProperties properties;
    private final byte[] secretBytes;

    public JwtUtil(ObjectMapper objectMapper, JwtProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("app.jwt.secret 未配置，请设置环境变量 JWT_SECRET");
        }
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            log.warn("app.jwt.secret 长度不足 32 字节，建议使用更长的随机密钥");
        }
    }

    /**
     * 生成令牌，使用配置的有效期。
     */
    public String generateToken(Long id, String username) {
        return generateToken(id, username, properties.getExpireSeconds());
    }

    /**
     * 生成指定有效期的令牌（expireSeconds 为负数可用于测试过期令牌）。
     */
    public String generateToken(Long id, String username, long expireSeconds) {
        long now = System.currentTimeMillis() / 1000;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("username", username);
        payload.put("exp", now + expireSeconds);
        try {
            String body = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(payload));
            String signingInput = HEADER_BASE64 + "." + body;
            return signingInput + "." + sign(signingInput);
        } catch (Exception e) {
            throw new IllegalStateException("生成 JWT 失败", e);
        }
    }

    /**
     * 校验签名、算法与有效期，成功返回载荷；任何校验失败均抛出 JwtException。
     */
    public JwtPayload parse(String token) {
        if (token == null || token.isBlank()) {
            throw new JwtException("未登录");
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 3) {
            throw new JwtException("无效的登录凭证");
        }
        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expected = sign(signingInput).getBytes(StandardCharsets.UTF_8);
            byte[] actual = parts[2].getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(expected, actual)) {
                throw new JwtException("无效的登录凭证");
            }
            JsonNode header = objectMapper.readTree(URL_DECODER.decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) {
                throw new JwtException("不支持的令牌算法");
            }
            JsonNode payload = objectMapper.readTree(URL_DECODER.decode(parts[1]));
            long expiresAt = payload.path("exp").asLong(0);
            long now = System.currentTimeMillis() / 1000;
            if (expiresAt <= now) {
                throw new JwtException("登录已过期，请重新登录");
            }
            JsonNode idNode = payload.get("id");
            String username = payload.path("username").asText(null);
            if (idNode == null || !idNode.canConvertToLong() || idNode.asLong() <= 0
                    || username == null || username.isBlank()) {
                throw new JwtException("无效的登录凭证");
            }
            return new JwtPayload(idNode.asLong(), username, expiresAt);
        } catch (JwtException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtException("无效的登录凭证", e);
        }
    }

    private String sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
            return URL_ENCODER.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }
}

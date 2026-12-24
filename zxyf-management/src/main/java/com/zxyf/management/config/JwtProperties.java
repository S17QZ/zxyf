package com.zxyf.management.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置（application.yml 的 app.jwt 节点）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** HS256 签名密钥，建议至少 32 字节；生产环境通过环境变量 JWT_SECRET 注入 */
    private String secret;

    /** 令牌有效期（秒），默认 12 小时；可通过 JWT_EXPIRE_SECONDS 覆盖 */
    private long expireSeconds = 43200;
}

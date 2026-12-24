package com.zxyf.management.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Data
@Component
@ConfigurationProperties(prefix = "app.oss")
public class OssProperties {

    private boolean enabled;

    private String endpoint;

    private String accessKeyId;

    private String accessKeySecret;

    private String bucketName;

    private String keyPrefix = "zxyf/emp/";

    /** 对外访问的域名，例如 https://bucket.oss-cn-beijing.aliyuncs.com；为空时自动拼接 */
    private String publicBaseUrl;

    /**
     * 图片访问方式：
     * proxy（默认）—— 由后端 GET /files/** 代理读取 OSS 对象，适用于私有读 Bucket；
     * direct —— 直接返回 OSS 公共读直链。
     */
    private String accessMode = "proxy";

    /** 代理访问的对外基地址（例如 https://api.example.com）；为空时返回相对路径 /files/... */
    private String proxyBaseUrl;

    /** 是否使用后端代理方式对外提供图片访问 */
    public boolean isProxyMode() {
        return !"direct".equalsIgnoreCase(accessMode == null ? "" : accessMode.trim());
    }

    public boolean isConfigured() {
        return enabled
                && StringUtils.hasText(endpoint)
                && StringUtils.hasText(accessKeyId)
                && StringUtils.hasText(accessKeySecret)
                && StringUtils.hasText(bucketName);
    }
}

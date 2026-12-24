package com.zxyf.management.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.zxyf.management.common.BizException;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 延迟创建 OSS 客户端：未配置 OSS 时应用仍可正常启动，调用上传接口时返回明确提示。
 */
@Component
@RequiredArgsConstructor
public class OssClientProvider {

    private final OssProperties properties;

    private volatile OSS client;

    public OSS getClient() {
        if (!properties.isConfigured()) {
            throw new BizException("文件上传服务未配置，请设置 OSS_ENABLED=true 并提供阿里云 OSS 密钥");
        }
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    client = new OSSClientBuilder().build(
                            properties.getEndpoint(),
                            properties.getAccessKeyId(),
                            properties.getAccessKeySecret());
                }
            }
        }
        return client;
    }

    @PreDestroy
    public void shutdown() {
        synchronized (this) {
            if (client != null) {
                client.shutdown();
                client = null;
            }
        }
    }
}

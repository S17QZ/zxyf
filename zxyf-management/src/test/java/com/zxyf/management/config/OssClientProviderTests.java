package com.zxyf.management.config;

import com.zxyf.management.common.BizException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OssClientProviderTests {

    @Test
    void refusesToCreateClientWhenOssIsNotConfigured() {
        OssClientProvider provider = new OssClientProvider(new OssProperties());

        assertThatThrownBy(provider::getClient)
                .isInstanceOf(BizException.class)
                .hasMessage("文件上传服务未配置，请设置 OSS_ENABLED=true 并提供阿里云 OSS 密钥");
    }

    @Test
    void treatsEnabledWithoutKeysAsNotConfigured() {
        OssProperties properties = new OssProperties();
        properties.setEnabled(true);
        properties.setEndpoint("oss-cn-beijing.aliyuncs.com");
        properties.setBucketName("example-bucket");
        OssClientProvider provider = new OssClientProvider(properties);

        assertThatThrownBy(provider::getClient).isInstanceOf(BizException.class);
    }
}

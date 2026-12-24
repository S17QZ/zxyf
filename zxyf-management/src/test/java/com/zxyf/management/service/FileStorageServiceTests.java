package com.zxyf.management.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.ObjectMetadata;
import com.zxyf.management.common.BizException;
import com.zxyf.management.config.OssClientProvider;
import com.zxyf.management.config.OssProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FileStorageServiceTests {

    private OSS oss;
    private OssClientProvider ossClientProvider;
    private OssProperties properties;
    private FileStorageService service;

    @BeforeEach
    void setUp() {
        oss = mock(OSS.class);
        ossClientProvider = mock(OssClientProvider.class);
        when(ossClientProvider.getClient()).thenReturn(oss);
        properties = new OssProperties();
        properties.setEndpoint("oss-cn-beijing.aliyuncs.com");
        properties.setAccessKeyId("test-access-key-id");
        properties.setAccessKeySecret("test-access-key-secret");
        properties.setBucketName("test-bucket");
        properties.setKeyPrefix("zxyf/emp/");
        properties.setPublicBaseUrl(null);
        service = new FileStorageService(ossClientProvider, properties);
    }

    @Test
    void uploadsPngToOssAndReturnsProxyUrl() {
        byte[] content = pngBytes();
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", content);

        String url = service.storeImage(file);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<ObjectMetadata> metadataCaptor = ArgumentCaptor.forClass(ObjectMetadata.class);
        verify(oss).putObject(eq("test-bucket"), keyCaptor.capture(), any(InputStream.class), metadataCaptor.capture());
        String key = keyCaptor.getValue();
        assertThat(key).matches("zxyf/emp/\\d{4}/\\d{2}/\\d{2}/[0-9a-f]{32}\\.png");
        assertThat(url).isEqualTo("/files/" + key);
        assertThat(metadataCaptor.getValue().getContentType()).isEqualTo("image/png");
        assertThat(metadataCaptor.getValue().getContentLength()).isEqualTo(content.length);
    }

    @Test
    void uploadsJpegWithJpgOrJpegExtension() {
        byte[] content = jpegBytes();
        String url = service.storeImage(new MockMultipartFile("file", "avatar.JPEG", "image/jpeg", content));

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<ObjectMetadata> metadataCaptor = ArgumentCaptor.forClass(ObjectMetadata.class);
        verify(oss).putObject(eq("test-bucket"), keyCaptor.capture(), any(InputStream.class), metadataCaptor.capture());
        assertThat(keyCaptor.getValue()).matches("zxyf/emp/\\d{4}/\\d{2}/\\d{2}/[0-9a-f]{32}\\.jpeg");
        assertThat(url).isEqualTo("/files/" + keyCaptor.getValue());
        assertThat(metadataCaptor.getValue().getContentType()).isEqualTo("image/jpeg");
    }

    @Test
    void directModeReturnsOssPublicUrl() {
        properties.setAccessMode("direct");
        properties.setPublicBaseUrl("https://test-bucket.oss-cn-beijing.aliyuncs.com/");
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes());

        String url = service.storeImage(file);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(oss).putObject(eq("test-bucket"), keyCaptor.capture(), any(InputStream.class), any(ObjectMetadata.class));
        assertThat(url).isEqualTo("https://test-bucket.oss-cn-beijing.aliyuncs.com/" + keyCaptor.getValue());
    }

    @Test
    void proxyModePrependsConfiguredProxyBaseUrl() {
        properties.setProxyBaseUrl("https://api.example.com/");
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes());

        String url = service.storeImage(file);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(oss).putObject(eq("test-bucket"), keyCaptor.capture(), any(InputStream.class), any(ObjectMetadata.class));
        assertThat(url).isEqualTo("https://api.example.com/files/" + keyCaptor.getValue());
    }

    @Test
    void rejectsInvalidExtensionAndFakeImageHeader() {
        assertBadFormat(new MockMultipartFile("file", "avatar.gif", "image/gif", jpegBytes()));
        assertBadFormat(new MockMultipartFile("file", "avatar.png", "image/png", "not an image".getBytes()));
        // 内容实际是 PNG，但扩展名是 jpg，不一致同样拒绝
        assertBadFormat(new MockMultipartFile("file", "avatar.jpg", "image/jpeg", pngBytes()));
        verifyNoInteractions(oss);
    }

    @Test
    void rejectsOversizedImage() {
        byte[] huge = new byte[(int) FileStorageService.MAX_IMAGE_SIZE + 1];
        System.arraycopy(pngBytes(), 0, huge, 0, 8);
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", huge);

        assertThatThrownBy(() -> service.storeImage(file))
                .isInstanceOf(BizException.class)
                .hasMessage("图片过大，上传失败");
        verifyNoInteractions(oss);
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);

        assertThatThrownBy(() -> service.storeImage(file))
                .isInstanceOf(BizException.class)
                .hasMessage("请选择要上传的文件");
        verifyNoInteractions(oss);
    }

    @Test
    void reportsNotConfiguredWhenOssIsDisabled() {
        when(ossClientProvider.getClient()).thenThrow(new BizException(
                "文件上传服务未配置，请设置 OSS_ENABLED=true 并提供阿里云 OSS 密钥"));
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes());

        assertThatThrownBy(() -> service.storeImage(file))
                .isInstanceOf(BizException.class)
                .hasMessage("文件上传服务未配置，请设置 OSS_ENABLED=true 并提供阿里云 OSS 密钥");
        verifyNoInteractions(oss);
    }

    @Test
    void resolvesOwnBucketDirectUrlToProxyUrl() {
        String stored = "https://test-bucket.oss-cn-beijing.aliyuncs.com/zxyf/emp/2026/12/23/abc.png";

        assertThat(service.resolveImageUrl(stored)).isEqualTo("/files/zxyf/emp/2026/12/23/abc.png");
    }

    @Test
    void resolvesConfiguredPublicBaseUrlToProxyUrl() {
        properties.setPublicBaseUrl("https://cdn.example.com/");
        String stored = "https://cdn.example.com/zxyf/emp/2026/12/23/abc.png?x=1";

        assertThat(service.resolveImageUrl(stored)).isEqualTo("/files/zxyf/emp/2026/12/23/abc.png");
    }

    @Test
    void keepsExternalAndAlreadyProxiedUrls() {
        assertThat(service.resolveImageUrl("https://example.com/a.jpg")).isEqualTo("https://example.com/a.jpg");
        assertThat(service.resolveImageUrl("/files/zxyf/emp/2026/12/23/abc.png"))
                .isEqualTo("/files/zxyf/emp/2026/12/23/abc.png");
        assertThat(service.resolveImageUrl(null)).isNull();
        // 本 Bucket 但不在上传前缀下的对象不转换为代理地址
        assertThat(service.resolveImageUrl("https://test-bucket.oss-cn-beijing.aliyuncs.com/other/a.png"))
                .isEqualTo("https://test-bucket.oss-cn-beijing.aliyuncs.com/other/a.png");
    }

    @Test
    void directModeKeepsOriginalImageUrl() {
        properties.setAccessMode("direct");
        String stored = "https://test-bucket.oss-cn-beijing.aliyuncs.com/zxyf/emp/2026/12/23/abc.png";

        assertThat(service.resolveImageUrl(stored)).isEqualTo(stored);
    }

    @Test
    void loadsImageFromOssForReadableKey() {
        byte[] content = pngBytes();
        OSSObject object = mock(OSSObject.class);
        when(object.getObjectContent()).thenReturn(new ByteArrayInputStream(content));
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType("image/png");
        when(object.getObjectMetadata()).thenReturn(metadata);
        when(oss.getObject("test-bucket", "zxyf/emp/2026/12/23/abc.png")).thenReturn(object);

        Optional<FileStorageService.StoredImage> loaded = service.loadImage("zxyf/emp/2026/12/23/abc.png");

        assertThat(loaded).isPresent();
        assertThat(loaded.get().content()).isEqualTo(content);
        assertThat(loaded.get().contentType()).isEqualTo("image/png");
    }

    @Test
    void loadImageRejectsUnsafeOrForeignKeysWithoutTouchingOss() {
        assertThat(service.loadImage("../secret.png")).isEmpty();
        assertThat(service.loadImage("zxyf/emp/../../secret.png")).isEmpty();
        assertThat(service.loadImage("zxyf/other/abc.png")).isEmpty();
        assertThat(service.loadImage("zxyf/emp/a b.png")).isEmpty();
        assertThat(service.loadImage("")).isEmpty();
        assertThat(service.loadImage(null)).isEmpty();
        verifyNoInteractions(oss);
    }

    @Test
    void loadImageReturnsEmptyWhenObjectIsNotImage() {
        OSSObject object = mock(OSSObject.class);
        when(object.getObjectContent()).thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType("application/octet-stream");
        when(object.getObjectMetadata()).thenReturn(metadata);
        when(oss.getObject("test-bucket", "zxyf/emp/2026/12/23/a.exe")).thenReturn(object);

        assertThat(service.loadImage("zxyf/emp/2026/12/23/a.exe")).isEmpty();
    }

    @Test
    void loadImageReturnsEmptyWhenObjectMissing() {
        OSSException notFound = mock(OSSException.class);
        when(notFound.getErrorCode()).thenReturn("NoSuchKey");
        when(oss.getObject(anyString(), anyString())).thenThrow(notFound);

        assertThat(service.loadImage("zxyf/emp/2026/12/23/missing.png")).isEmpty();
    }

    @Test
    void loadImageReportsUnavailableOnOssError() {
        OSSException denied = mock(OSSException.class);
        when(denied.getErrorCode()).thenReturn("AccessDenied");
        when(oss.getObject(anyString(), anyString())).thenThrow(denied);

        assertThatThrownBy(() -> service.loadImage("zxyf/emp/2026/12/23/abc.png"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件读取服务暂时不可用，请稍后重试");
    }

    private void assertBadFormat(MockMultipartFile file) {
        assertThatThrownBy(() -> service.storeImage(file))
                .isInstanceOf(BizException.class)
                .hasMessage("格式错误，上传失败");
    }

    private byte[] pngBytes() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
    }

    private byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46};
    }
}

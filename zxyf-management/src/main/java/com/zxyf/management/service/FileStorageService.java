package com.zxyf.management.service;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.ObjectMetadata;
import com.zxyf.management.common.BizException;
import com.zxyf.management.config.OssClientProvider;
import com.zxyf.management.config.OssProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 阿里云 OSS 图片存储：仅允许 2MB 以内的 PNG / JPG / JPEG，并校验文件头。
 *
 * <p>访问方式由 {@code app.oss.access-mode} 决定：</p>
 * <ul>
 *   <li>{@code proxy}（默认）：上传接口返回 {@code /files/{objectKey}}，由 {@link com.zxyf.management.controller.FileController}
 *       从 OSS 读取后经后端输出，适用于私有读 Bucket；</li>
 *   <li>{@code direct}：返回 OSS 公共读直链（要求 Bucket 允许公共读）。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    public static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;

    /** 后端代理图片的路径前缀，与 FileController 的映射保持一致 */
    public static final String FILES_PATH_PREFIX = "/files/";

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg");
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /** 允许代理读取的对象 Key 字符范围：禁止空格、反斜杠、百分号等，防止路径穿越与任意对象读取 */
    private static final Pattern READABLE_KEY_PATTERN = Pattern.compile("[A-Za-z0-9._/-]+");
    private static final int MAX_KEY_LENGTH = 255;

    private final OssClientProvider ossClientProvider;
    private final OssProperties ossProperties;

    /**
     * 上传图片到 OSS，返回可直接访问的图片 URL（代理模式为 /files/{objectKey}，直链模式为 OSS URL）。
     */
    public String storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的文件");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new BizException("图片过大，上传失败");
        }
        String extension = extractExtension(file.getOriginalFilename());
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException("格式错误，上传失败");
        }
        String detectedFormat = detectFormat(readHeader(file));
        if (!matchesExtension(detectedFormat, extension)) {
            throw new BizException("格式错误，上传失败");
        }

        String objectKey = buildObjectKey(extension);
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType("png".equals(detectedFormat) ? "image/png" : "image/jpeg");
        metadata.setContentLength(file.getSize());
        metadata.setCacheControl("public, max-age=31536000");

        OSS ossClient = ossClientProvider.getClient();
        try (InputStream inputStream = file.getInputStream()) {
            ossClient.putObject(ossProperties.getBucketName(), objectKey, inputStream, metadata);
        } catch (IOException | OSSException | ClientException e) {
            log.error("OSS upload failed, objectKey={}", objectKey, e);
            throw new BizException("文件上传失败，请稍后重试");
        }
        return buildDeliveryUrl(objectKey);
    }

    /**
     * 把数据库中保存的头像地址转换为当前可访问的地址：
     * 代理模式下，本 Bucket 的历史直链会转换为 /files/{objectKey}；其它地址原样返回。
     */
    public String resolveImageUrl(String storedUrl) {
        if (storedUrl == null || storedUrl.isBlank() || !ossProperties.isProxyMode()) {
            return storedUrl;
        }
        String key = extractOwnObjectKey(storedUrl);
        if (key == null) {
            return storedUrl;
        }
        return buildProxyUrl(key);
    }

    /**
     * 读取可供代理输出的图片。
     *
     * @param rawKey 去掉 /files/ 前缀后的对象 Key
     * @return 图片内容与 Content-Type；Key 非法、对象不存在或不是支持的图片类型时返回空
     * @throws BizException OSS 服务未配置或读取失败
     */
    public Optional<StoredImage> loadImage(String rawKey) {
        String key = normalizeReadableKey(rawKey);
        if (key == null) {
            return Optional.empty();
        }
        OSS ossClient = ossClientProvider.getClient();
        try {
            OSSObject object = ossClient.getObject(ossProperties.getBucketName(), key);
            try (InputStream inputStream = object.getObjectContent()) {
                byte[] content = inputStream.readAllBytes();
                String contentType = resolveImageContentType(object.getObjectMetadata().getContentType(), key);
                if (contentType == null) {
                    return Optional.empty();
                }
                return Optional.of(new StoredImage(content, contentType));
            }
        } catch (OSSException e) {
            if ("NoSuchKey".equals(e.getErrorCode())) {
                return Optional.empty();
            }
            log.error("OSS read failed, objectKey={}", key, e);
            throw new BizException("文件读取服务暂时不可用，请稍后重试");
        } catch (ClientException | IOException e) {
            log.error("OSS read failed, objectKey={}", key, e);
            throw new BizException("文件读取服务暂时不可用，请稍后重试");
        }
    }

    private String buildObjectKey(String extension) {
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        return normalizedKeyPrefix() + LocalDate.now().format(DATE_PATH) + "/" + storedName;
    }

    private String normalizedKeyPrefix() {
        String prefix = ossProperties.getKeyPrefix() == null ? "" : ossProperties.getKeyPrefix().trim();
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        if (!prefix.isEmpty() && !prefix.endsWith("/")) {
            prefix += "/";
        }
        return prefix;
    }

    /** 上传成功后对外给出的访问地址：代理模式返回 /files/{key}，直链模式返回 OSS 公共读 URL */
    private String buildDeliveryUrl(String objectKey) {
        return ossProperties.isProxyMode() ? buildProxyUrl(objectKey) : buildPublicUrl(objectKey);
    }

    private String buildProxyUrl(String objectKey) {
        String base = ossProperties.getProxyBaseUrl() == null ? "" : ossProperties.getProxyBaseUrl().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + FILES_PATH_PREFIX + objectKey;
    }

    private String buildPublicUrl(String objectKey) {
        String baseUrl = ossProperties.getPublicBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            String endpoint = ossProperties.getEndpoint() == null ? "" : ossProperties.getEndpoint();
            endpoint = endpoint.replaceFirst("^https?://", "");
            while (endpoint.endsWith("/")) {
                endpoint = endpoint.substring(0, endpoint.length() - 1);
            }
            baseUrl = "https://" + ossProperties.getBucketName() + "." + endpoint;
        }
        while (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        return baseUrl + "/" + objectKey;
    }

    /**
     * 从本 Bucket 的历史直链中提取对象 Key（仅识别 public-base-url 或 bucket.endpoint 形式）。
     * 不是本 Bucket 的地址、Key 不在上传前缀内或包含非法字符时返回 null。
     */
    private String extractOwnObjectKey(String storedUrl) {
        String url = storedUrl.trim();
        for (String base : ownBaseUrls()) {
            if (base.isEmpty()) {
                continue;
            }
            String prefix = base.endsWith("/") ? base : base + "/";
            if (url.startsWith(prefix)) {
                String key = url.substring(prefix.length());
                int end = key.length();
                int query = key.indexOf('?');
                if (query >= 0) {
                    end = Math.min(end, query);
                }
                int hash = key.indexOf('#');
                if (hash >= 0) {
                    end = Math.min(end, hash);
                }
                return normalizeReadableKey(key.substring(0, end));
            }
        }
        return null;
    }

    private java.util.List<String> ownBaseUrls() {
        String endpoint = ossProperties.getEndpoint() == null ? "" : ossProperties.getEndpoint().trim();
        endpoint = endpoint.replaceFirst("^https?://", "");
        while (endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        String bucket = ossProperties.getBucketName() == null ? "" : ossProperties.getBucketName().trim();
        String derivedBase = bucket.isEmpty() || endpoint.isEmpty() ? "" : "https://" + bucket + "." + endpoint;
        String publicBase = ossProperties.getPublicBaseUrl() == null ? "" : ossProperties.getPublicBaseUrl().trim();
        while (publicBase.endsWith("/")) {
            publicBase = publicBase.substring(0, publicBase.length() - 1);
        }
        return java.util.List.of(publicBase, derivedBase);
    }

    /**
     * 校验并规范化可读 Key：仅允许上传前缀下、由安全字符组成且不含路径穿越片段的 Key。
     */
    private String normalizeReadableKey(String rawKey) {
        if (rawKey == null) {
            return null;
        }
        String key = rawKey.trim();
        while (key.startsWith("/")) {
            key = key.substring(1);
        }
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            return null;
        }
        if (key.contains("..") || key.contains("\\") || key.contains("//")) {
            return null;
        }
        if (!READABLE_KEY_PATTERN.matcher(key).matches()) {
            return null;
        }
        String prefix = normalizedKeyPrefix();
        if (!prefix.isEmpty() && !key.startsWith(prefix)) {
            return null;
        }
        return key;
    }

    /** 仅允许输出 PNG / JPEG，避免把非图片或可执行内容通过代理路径直接输出 */
    private String resolveImageContentType(String contentType, String objectKey) {
        if (contentType != null) {
            String normalized = contentType.toLowerCase(Locale.ROOT).split(";")[0].trim();
            if ("image/png".equals(normalized)) {
                return "image/png";
            }
            if ("image/jpeg".equals(normalized) || "image/jpg".equals(normalized)) {
                return "image/jpeg";
            }
        }
        String extension = extractExtension(objectKey);
        if ("png".equals(extension)) {
            return "image/png";
        }
        if ("jpg".equals(extension) || "jpeg".equals(extension)) {
            return "image/jpeg";
        }
        return null;
    }

    private String extractExtension(String originalFilename) {
        if (originalFilename == null) {
            return null;
        }
        String filename = originalFilename.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return null;
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private byte[] readHeader(MultipartFile file) {
        byte[] header = new byte[8];
        try (InputStream inputStream = file.getInputStream()) {
            int read = inputStream.read(header);
            if (read <= 0) {
                return new byte[0];
            }
            if (read == header.length) {
                return header;
            }
            byte[] actual = new byte[read];
            System.arraycopy(header, 0, actual, 0, read);
            return actual;
        } catch (IOException e) {
            log.warn("Failed to read uploaded file header", e);
            throw new BizException("格式错误，上传失败");
        }
    }

    private String detectFormat(byte[] header) {
        if (header.length >= PNG_SIGNATURE.length) {
            boolean png = true;
            for (int i = 0; i < PNG_SIGNATURE.length; i++) {
                if (header[i] != PNG_SIGNATURE[i]) {
                    png = false;
                    break;
                }
            }
            if (png) {
                return "png";
            }
        }
        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "jpeg";
        }
        return null;
    }

    private boolean matchesExtension(String detectedFormat, String extension) {
        if ("png".equals(detectedFormat)) {
            return "png".equals(extension);
        }
        if ("jpeg".equals(detectedFormat)) {
            return "jpg".equals(extension) || "jpeg".equals(extension);
        }
        return false;
    }

    /** 经后端代理输出的图片内容 */
    public record StoredImage(byte[] content, String contentType) {
    }
}

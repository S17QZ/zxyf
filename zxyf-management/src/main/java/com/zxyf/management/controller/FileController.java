package com.zxyf.management.controller;

import com.zxyf.management.common.BizException;
import com.zxyf.management.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * 图片读取代理：GET /files/{objectKey}。
 *
 * <p>Bucket 为私有读时，浏览器无法直接访问 OSS 直链；上传接口返回 {@code /files/{objectKey}}，
 * 由本接口从 OSS 读取后经后端输出。对象 Key 含随机 UUID 且只允许上传前缀下的安全字符，
 * 无法枚举或读取其它对象。图片会通过 {@code <img>} 标签加载，无法携带 token 请求头，因此该路径不要求登录。</p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class FileController {

    private static final Duration CACHE_TTL = Duration.ofDays(365);

    private final FileStorageService fileStorageService;

    @GetMapping("/files/**")
    public ResponseEntity<byte[]> read(HttpServletRequest request) {
        String key = extractKey(request);
        if (key == null) {
            return ResponseEntity.notFound().build();
        }
        try {
            Optional<FileStorageService.StoredImage> image = fileStorageService.loadImage(key);
            if (image.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            FileStorageService.StoredImage stored = image.get();
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.maxAge(CACHE_TTL).cachePublic().immutable())
                    .contentType(MediaType.parseMediaType(stored.contentType()))
                    .contentLength(stored.content().length)
                    .body(stored.content());
        } catch (BizException ex) {
            // 不向前端暴露 OSS 配置/密钥等细节，只记录日志
            log.warn("Image proxy unavailable, key={}: {}", key, ex.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    private String extractKey(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        if (!path.startsWith(FileStorageService.FILES_PATH_PREFIX)) {
            return null;
        }
        String rawKey = path.substring(FileStorageService.FILES_PATH_PREFIX.length());
        try {
            return UriUtils.decode(rawKey, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

package com.zxyf.management.controller;

import com.zxyf.management.common.BizException;
import com.zxyf.management.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 图片代理接口测试：GET /files/** 无需 token，仅输出图片内容，失败时返回 404 / 503。
 */
@SpringBootTest
@AutoConfigureMockMvc
class FileControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FileStorageService fileStorageService;

    private static final String KEY = "zxyf/emp/2026/12/23/0123456789abcdef0123456789abcdef.png";
    private static final byte[] IMAGE_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    @Test
    void servesImageWithoutToken() throws Exception {
        when(fileStorageService.loadImage(KEY))
                .thenReturn(Optional.of(new FileStorageService.StoredImage(IMAGE_BYTES, "image/png")));

        mockMvc.perform(get("/files/" + KEY))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(IMAGE_BYTES))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("max-age=31536000"),
                                org.hamcrest.Matchers.containsString("public"),
                                org.hamcrest.Matchers.containsString("immutable"))));
    }

    @Test
    void supportsHeadRequest() throws Exception {
        when(fileStorageService.loadImage(KEY))
                .thenReturn(Optional.of(new FileStorageService.StoredImage(IMAGE_BYTES, "image/png")));

        mockMvc.perform(head("/files/" + KEY))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, IMAGE_BYTES.length));
    }

    @Test
    void returns404WhenImageMissing() throws Exception {
        when(fileStorageService.loadImage(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/files/zxyf/emp/2026/12/23/missing.png"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returns404ForPathTraversalAttempt() throws Exception {
        when(fileStorageService.loadImage(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/files/zxyf/emp/../../secret.png"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returns503WhenOssUnavailable() throws Exception {
        when(fileStorageService.loadImage(anyString()))
                .thenThrow(new BizException("文件读取服务暂时不可用，请稍后重试"));

        mockMvc.perform(get("/files/" + KEY))
                .andExpect(status().isServiceUnavailable());
    }
}

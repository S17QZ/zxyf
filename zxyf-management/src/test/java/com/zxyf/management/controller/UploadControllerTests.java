package com.zxyf.management.controller;

import com.zxyf.management.common.BizException;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import com.zxyf.management.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UploadControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FileStorageService fileStorageService;

    @Autowired
    private JwtUtil jwtUtil;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
    }

    /** 统一为上传接口请求携带登录令牌 */
    private ResultActions perform(MockHttpServletRequestBuilder builder) throws Exception {
        return mockMvc.perform(builder.header(LoginInterceptor.TOKEN_HEADER, token));
    }

    @Test
    void uploadReturnsOssUrl() throws Exception {
        String url = "https://example-bucket.oss-cn-beijing.aliyuncs.com/zxyf/emp/2026/12/23/test.png";
        when(fileStorageService.storeImage(any())).thenReturn(url);
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{1, 2, 3});

        perform(multipart("/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data").value(url));
        verify(fileStorageService).storeImage(any());
    }

    @Test
    void uploadReturnsBusinessErrorFromStorageService() throws Exception {
        when(fileStorageService.storeImage(any())).thenThrow(new BizException("格式错误，上传失败"));
        MockMultipartFile file = new MockMultipartFile("file", "avatar.gif", "image/gif", new byte[]{1, 2, 3});

        perform(multipart("/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("格式错误，上传失败"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void uploadWithoutFilePartReturnsFriendlyMessage() throws Exception {
        perform(multipart("/upload"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("缺少上传文件参数: file"));
    }

    @Test
    void uploadWithJsonContentTypeReturnsMultipartHint() throws Exception {
        perform(post("/upload").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("请求体格式错误，请使用 multipart/form-data 上传文件，字段名为 file"));
    }
}

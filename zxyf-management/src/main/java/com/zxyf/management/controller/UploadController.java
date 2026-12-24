package com.zxyf.management.controller;

import com.zxyf.management.common.Result;
import com.zxyf.management.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传接口：POST /upload，multipart/form-data，字段名 file。
 */
@RestController
@RequestMapping("/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileStorageService fileStorageService;

    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        String url = fileStorageService.storeImage(file);
        return Result.success(url);
    }
}

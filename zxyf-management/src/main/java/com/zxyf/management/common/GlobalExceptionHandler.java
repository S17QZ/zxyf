package com.zxyf.management.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException ex) {
        log.warn("Business error: {}", ex.getMessage());
        return Result.error(ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("参数校验失败");
        return Result.error(message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleMessageNotReadable(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getCause();
        if (cause == null) {
            return Result.error("请求体不能为空或格式错误");
        }
        if (cause instanceof InvalidFormatException invalid) {
            Class<?> targetType = invalid.getTargetType();
            if (targetType != null && (LocalDate.class.equals(targetType) || LocalDateTime.class.equals(targetType))) {
                String pattern = LocalDate.class.equals(targetType) ? "yyyy-MM-dd" : "yyyy-MM-dd'T'HH:mm:ss";
                String field = "";
                if (invalid.getPath() != null && !invalid.getPath().isEmpty()) {
                    field = invalid.getPath().get(invalid.getPath().size() - 1).getFieldName();
                }
                return Result.error(field == null || field.isBlank()
                        ? "请求体日期格式错误，应为 " + pattern
                        : "请求体格式错误：字段 " + field + " 的日期格式应为 " + pattern);
            }
            return Result.error("请求体字段格式错误");
        }
        if (cause instanceof DateTimeParseException) {
            return Result.error("请求体日期格式错误，日期应为 yyyy-MM-dd");
        }
        if (cause instanceof JsonProcessingException) {
            return Result.error("请求体不是合法的 JSON 格式，请检查逗号、引号和括号");
        }
        return Result.error("请求体格式错误");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return Result.error("请求体格式错误，请将 Content-Type 设置为 application/json");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException ex) {
        return Result.error("缺少必填参数: " + ex.getParameterName());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public Result<Void> handleMissingPart(MissingServletRequestPartException ex) {
        return Result.error("缺少上传文件参数: " + ex.getRequestPartName());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return Result.error("图片过大，上传失败");
    }

    @ExceptionHandler(MultipartException.class)
    public Result<Void> handleMultipartException(MultipartException ex, HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return Result.error("请求体格式错误，请使用 multipart/form-data 上传文件，字段名为 file");
        }
        log.warn("File upload failed: {}", ex.getMessage());
        return Result.error("文件上传失败");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return Result.error("参数类型错误: " + ex.getName());
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception ex) {
        log.error("Unhandled exception", ex);
        return Result.error("服务器内部错误");
    }
}

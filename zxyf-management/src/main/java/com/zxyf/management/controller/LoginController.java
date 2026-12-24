package com.zxyf.management.controller;

import com.zxyf.management.common.Result;
import com.zxyf.management.dto.LoginRequest;
import com.zxyf.management.service.LoginService;
import com.zxyf.management.vo.LoginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 员工登录接口。
 */
@RestController
@RequiredArgsConstructor
public class LoginController {

    private final LoginService loginService;

    /**
     * 员工登录：POST /login，成功返回员工基本信息与 JWT 令牌。
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(loginService.login(request));
    }
}

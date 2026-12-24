package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zxyf.management.common.BizException;
import com.zxyf.management.dto.LoginRequest;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.service.LoginService;
import com.zxyf.management.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 登录业务实现：使用 emp 表的 username / password 校验身份，成功后签发 JWT。
 */
@Service
@RequiredArgsConstructor
public class LoginServiceImpl implements LoginService {

    private static final String WRONG_CREDENTIALS = "用户名或密码错误";

    private final EmpMapper empMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Override
    public LoginVO login(LoginRequest request) {
        String username = request == null || request.getUsername() == null
                ? "" : request.getUsername().trim();
        String password = request == null || request.getPassword() == null
                ? "" : request.getPassword();
        if (username.isEmpty() || password.isEmpty()) {
            throw new BizException(WRONG_CREDENTIALS);
        }

        Emp emp = empMapper.selectOne(new LambdaQueryWrapper<Emp>()
                .eq(Emp::getUsername, username));
        // 用户不存在与密码错误返回同一提示，避免泄露账号是否存在
        if (emp == null || !passwordMatches(password, emp.getPassword())) {
            throw new BizException(WRONG_CREDENTIALS);
        }

        String token = jwtUtil.generateToken(emp.getId(), emp.getUsername());
        return new LoginVO(emp.getId(), emp.getUsername(), emp.getName(), token);
    }

    /**
     * 数据库存储 BCrypt 哈希时使用 BCrypt 校验；同时兼容历史明文密码（仅用于本地过渡）。
     */
    private boolean passwordMatches(String rawPassword, String storedPassword) {
        if (storedPassword == null || storedPassword.isBlank()) {
            return false;
        }
        if (storedPassword.startsWith("$2a$") || storedPassword.startsWith("$2b$")
                || storedPassword.startsWith("$2y$")) {
            try {
                return passwordEncoder.matches(rawPassword, storedPassword);
            } catch (IllegalArgumentException ex) {
                return false;
            }
        }
        return MessageDigest.isEqual(
                storedPassword.getBytes(StandardCharsets.UTF_8),
                rawPassword.getBytes(StandardCharsets.UTF_8));
    }
}
